package bipotheking.net.duora.piloto.infra;

import static org.assertj.core.api.Assertions.assertThat;

import bipotheking.net.duora.piloto.dominio.NomesDeMetricas;
import bipotheking.net.duora.web.BancoDeTeste;
import java.time.Instant;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

class RepositorioDeMetricasJdbcTest extends BancoDeTeste {

  @Autowired private RepositorioDeMetricasJdbc repositorio;
  @Autowired private PlatformTransactionManager transacoes;

  @Test
  void gravarComMapaVazioNaoFalha() {
    LocalDate dia = LocalDate.of(2026, 11, 20);

    repositorio.gravar(dia, Map.of(), INICIO);

    long linhas = jdbc.sql("select count(*) from metrica_diaria").query(Long.class).single();
    assertThat(linhas).isZero();
    assertThat(repositorio.ler(dia, dia)).isEmpty();
  }

  @Test
  void gravarEmLoteFazUpsertAtomico() {
    LocalDate dia = LocalDate.of(2026, 11, 20);
    LocalDate proximoDia = dia.plusDays(1);
    Map<String, Long> iniciais = new LinkedHashMap<>();
    Map<String, Long> atualizados = new LinkedHashMap<>();
    for (int i = 0; i < NomesDeMetricas.TODOS.size(); i++) {
      String nome = NomesDeMetricas.TODOS.get(i);
      iniciais.put(nome, i + 1L);
      atualizados.put(nome, i + 101L);
    }

    repositorio.gravar(dia, iniciais, INICIO);

    long operacoesIniciais =
        jdbc.sql(
                """
                select count(distinct (xmin::text || ':' || cmin::text))
                from metrica_diaria
                where dia = :dia
                """)
            .param("dia", dia)
            .query(Long.class)
            .single();
    assertThat(operacoesIniciais).isEqualTo(1L);

    Instant segundoCalculo = INICIO.plusSeconds(3600);
    repositorio.gravar(dia, atualizados, segundoCalculo);

    long linhasDia =
        jdbc.sql("select count(*) from metrica_diaria where dia = :dia")
            .param("dia", dia)
            .query(Long.class)
            .single();
    long operacoesUpsert =
        jdbc.sql(
                """
                select count(distinct (xmin::text || ':' || cmin::text))
                from metrica_diaria
                where dia = :dia
                """)
            .param("dia", dia)
            .query(Long.class)
            .single();
    List<OffsetDateTime> instantesGravados =
        jdbc.sql("select distinct calculada_em from metrica_diaria where dia = :dia")
            .param("dia", dia)
            .query(OffsetDateTime.class)
            .list();

    assertThat(linhasDia).isEqualTo(NomesDeMetricas.TODOS.size());
    assertThat(operacoesUpsert).isEqualTo(1L);
    assertThat(instantesGravados)
        .containsExactly(OffsetDateTime.ofInstant(segundoCalculo, ZoneOffset.UTC));
    assertThat(repositorio.ler(dia, dia)).containsExactlyEntriesOf(Map.of(dia, atualizados));

    repositorio.gravar(
        proximoDia,
        Map.of(
            NomesDeMetricas.ENCONTROS_PUBLICOS, 5L, NomesDeMetricas.ESPERA_VAGA_MAX_SEGUNDOS, 10L),
        segundoCalculo);

    Map<String, Long> totais = repositorio.somarDesde(dia);
    assertThat(totais.get(NomesDeMetricas.ENCONTROS_PUBLICOS))
        .isEqualTo(atualizados.get(NomesDeMetricas.ENCONTROS_PUBLICOS) + 5L);
    assertThat(totais.get(NomesDeMetricas.ESPERA_VAGA_MAX_SEGUNDOS))
        .isEqualTo(atualizados.get(NomesDeMetricas.ESPERA_VAGA_MAX_SEGUNDOS));
  }

  @Test
  void explainDeLeituraDiariaUsaIndicePrimario() {
    LocalDate inicio = LocalDate.of(2026, 11, 10);
    for (int d = 0; d < 5; d++) {
      LocalDate dia = inicio.plusDays(d);
      Map<String, Long> valores = new LinkedHashMap<>();
      for (int i = 0; i < NomesDeMetricas.TODOS.size(); i++) {
        valores.put(NomesDeMetricas.TODOS.get(i), (long) (d + i));
      }
      repositorio.gravar(dia, valores, INICIO);
    }

    TransactionTemplate tx = new TransactionTemplate(transacoes);
    tx.executeWithoutResult(_ -> {
      jdbc.sql("set local enable_seqscan = off").update();
      String planoLer =
          String.join(
              "\n",
              jdbc.sql(
                      """
                      explain (format text)
                      select dia, nome, valor
                      from metrica_diaria
                      where dia >= :de
                        and dia <= :ate
                      order by dia asc, nome asc
                      """)
                  .param("de", inicio)
                  .param("ate", inicio.plusDays(4))
                  .query(String.class)
                  .list());
      String planoSomar =
          String.join(
              "\n",
              jdbc.sql(
                      """
                      explain (format text)
                      select nome,
                             case
                               when nome = :metricaMax then max(valor)::bigint
                               else sum(valor)::bigint
                             end as total
                      from metrica_diaria
                      where dia >= :inicio
                      group by nome
                      """)
                  .param("metricaMax", NomesDeMetricas.ESPERA_VAGA_MAX_SEGUNDOS)
                  .param("inicio", inicio)
                  .query(String.class)
                  .list());
      String planoPrimeiroDia =
          String.join(
              "\n",
              jdbc.sql(
                      "explain (format text) select dia from metrica_diaria order by dia asc limit 1")
                  .query(String.class)
                  .list());

      assertThat(planoLer).contains("Index").contains("metrica_diaria_pkey");
      assertThat(planoSomar).contains("Index").contains("metrica_diaria_pkey");
      assertThat(planoPrimeiroDia).contains("Index").contains("metrica_diaria_pkey");

      String planoDenunciasMotivo =
          String.join(
              "\n",
              jdbc.sql(
                      """
                      explain (format text)
                      select motivo, count(*) as total
                      from denuncia
                      where criada_em >= :inicio
                        and criada_em < :fim
                        and (denunciante is null or not (denunciante = any(:excluir)))
                        and not (denunciado = any(:excluir))
                      group by motivo
                      """)
                  .param("inicio", OffsetDateTime.ofInstant(INICIO, ZoneOffset.UTC))
                  .param("fim", OffsetDateTime.ofInstant(INICIO.plusSeconds(86400), ZoneOffset.UTC))
                  .param("excluir", new java.util.UUID[0])
                  .query(String.class)
                  .list());
      String planoDenunciasResolvidas =
          String.join(
              "\n",
              jdbc.sql(
                      """
                      explain (format text)
                      select motivo, origem, criada_em, resolvida_em
                      from denuncia
                      where situacao <> 'PENDENTE'
                        and resolvida_em >= :inicio
                        and resolvida_em < :fim
                        and (denunciante is null or not (denunciante = any(:excluir)))
                        and not (denunciado = any(:excluir))
                      """)
                  .param("inicio", OffsetDateTime.ofInstant(INICIO, ZoneOffset.UTC))
                  .param("fim", OffsetDateTime.ofInstant(INICIO.plusSeconds(86400), ZoneOffset.UTC))
                  .param("excluir", new java.util.UUID[0])
                  .query(String.class)
                  .list());
      String planoContasNovas =
          String.join(
              "\n",
              jdbc.sql(
                      """
                      explain (format text)
                      select count(*)
                      from conta
                      where ativada_em is not null
                        and ativada_em >= :inicio
                        and ativada_em < :fim
                        and not (id = any(:excluir))
                      """)
                  .param("inicio", OffsetDateTime.ofInstant(INICIO, ZoneOffset.UTC))
                  .param("fim", OffsetDateTime.ofInstant(INICIO.plusSeconds(86400), ZoneOffset.UTC))
                  .param("excluir", new java.util.UUID[0])
                  .query(String.class)
                  .list());

      assertThat(planoDenunciasMotivo).contains("Index").contains("denuncia_criada_em_idx");
      assertThat(planoDenunciasResolvidas)
          .contains("Index")
          .contains("denuncia_resolvida_piloto_idx");
      assertThat(planoContasNovas).contains("Index").contains("conta_ativada_em_idx");
    });
  }
}
