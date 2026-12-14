package bipotheking.net.duora.piloto.infra;

import bipotheking.net.duora.conta.ContaId;
import bipotheking.net.duora.piloto.dominio.RepositorioDeConfiguracao;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.Objects;
import java.util.Optional;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

/** Persistência JDBC da linha única de configuração viva do piloto ({@code V140}). */
@Repository
class ConfiguracaoDoPilotoJdbc implements RepositorioDeConfiguracao {

  private final JdbcClient jdbc;

  ConfiguracaoDoPilotoJdbc(JdbcClient jdbc) {
    this.jdbc = Objects.requireNonNull(jdbc, "jdbc");
  }

  @Override
  public Optional<ValoresDaConfiguracao> ler() {
    return jdbc.sql(
            """
            select cadastro_aberto, maximo_simultaneos, revelacao_gradual_ativa
            from configuracao_piloto
            where id = 1
            """)
        .query((rs, _) ->
            new ValoresDaConfiguracao(
                rs.getBoolean("cadastro_aberto"),
                rs.getInt("maximo_simultaneos"),
                rs.getBoolean("revelacao_gradual_ativa")))
        .optional();
  }

  @Override
  public void salvarCadastro(
      boolean cadastroAberto,
      int maximoPadrao,
      boolean revelacaoGradualPadrao,
      Instant alteradaEm,
      ContaId alteradaPor) {
    jdbc.sql(
            """
            insert into configuracao_piloto
              (id, cadastro_aberto, maximo_simultaneos, revelacao_gradual_ativa, alterada_em, alterada_por)
            values (1, :aberto, :maximoPadrao, :revelacaoPadrao, :em, :por)
            on conflict (id) do update
              set cadastro_aberto = excluded.cadastro_aberto,
                  alterada_em = excluded.alterada_em,
                  alterada_por = excluded.alterada_por
            """)
        .param("aberto", cadastroAberto)
        .param("maximoPadrao", maximoPadrao)
        .param("revelacaoPadrao", revelacaoGradualPadrao)
        .param("em", OffsetDateTime.ofInstant(alteradaEm, ZoneOffset.UTC))
        .param("por", alteradaPor.valor())
        .update();
  }

  @Override
  public void salvarCapacidade(
      int maximoSimultaneos,
      boolean cadastroAbertoPadrao,
      boolean revelacaoGradualPadrao,
      Instant alteradaEm,
      ContaId alteradaPor) {
    jdbc.sql(
            """
            insert into configuracao_piloto
              (id, cadastro_aberto, maximo_simultaneos, revelacao_gradual_ativa, alterada_em, alterada_por)
            values (1, :abertoPadrao, :maximo, :revelacaoPadrao, :em, :por)
            on conflict (id) do update
              set maximo_simultaneos = excluded.maximo_simultaneos,
                  alterada_em = excluded.alterada_em,
                  alterada_por = excluded.alterada_por
            """)
        .param("abertoPadrao", cadastroAbertoPadrao)
        .param("maximo", maximoSimultaneos)
        .param("revelacaoPadrao", revelacaoGradualPadrao)
        .param("em", OffsetDateTime.ofInstant(alteradaEm, ZoneOffset.UTC))
        .param("por", alteradaPor.valor())
        .update();
  }

  @Override
  public void salvarRevelacaoGradual(
      boolean revelacaoGradualAtiva,
      boolean cadastroAbertoPadrao,
      int maximoPadrao,
      Instant alteradaEm,
      ContaId alteradaPor) {
    jdbc.sql(
            """
            insert into configuracao_piloto
              (id, cadastro_aberto, maximo_simultaneos, revelacao_gradual_ativa, alterada_em, alterada_por)
            values (1, :abertoPadrao, :maximoPadrao, :revelacaoAtiva, :em, :por)
            on conflict (id) do update
              set revelacao_gradual_ativa = excluded.revelacao_gradual_ativa,
                  alterada_em = excluded.alterada_em,
                  alterada_por = excluded.alterada_por
            """)
        .param("abertoPadrao", cadastroAbertoPadrao)
        .param("maximoPadrao", maximoPadrao)
        .param("revelacaoAtiva", revelacaoGradualAtiva)
        .param("em", OffsetDateTime.ofInstant(alteradaEm, ZoneOffset.UTC))
        .param("por", alteradaPor.valor())
        .update();
  }
}
