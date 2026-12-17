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

  private enum ColunaAlvo {
    CADASTRO_ABERTO("cadastro_aberto = excluded.cadastro_aberto"),
    MAXIMO_SIMULTANEOS("maximo_simultaneos = excluded.maximo_simultaneos"),
    REVELACAO_GRADUAL_ATIVA("revelacao_gradual_ativa = excluded.revelacao_gradual_ativa");

    private final String sqlUpsert;

    ColunaAlvo(String atribuicao) {
      this.sqlUpsert =
          """
          insert into configuracao_piloto
            (id, cadastro_aberto, maximo_simultaneos, revelacao_gradual_ativa, alterada_em, alterada_por)
          values (1, :aberto, :maximo, :revelacaoAtiva, :em, :por)
          on conflict (id) do update
            set %s,
                alterada_em = excluded.alterada_em,
                alterada_por = excluded.alterada_por
          """
              .formatted(atribuicao);
    }
  }

  @Override
  public void salvarCadastro(
      boolean cadastroAberto,
      int maximoPadrao,
      boolean revelacaoGradualPadrao,
      Instant alteradaEm,
      ContaId alteradaPor) {
    salvar(
        ColunaAlvo.CADASTRO_ABERTO,
        cadastroAberto,
        maximoPadrao,
        revelacaoGradualPadrao,
        alteradaEm,
        alteradaPor);
  }

  @Override
  public void salvarCapacidade(
      int maximoSimultaneos,
      boolean cadastroAbertoPadrao,
      boolean revelacaoGradualPadrao,
      Instant alteradaEm,
      ContaId alteradaPor) {
    salvar(
        ColunaAlvo.MAXIMO_SIMULTANEOS,
        cadastroAbertoPadrao,
        maximoSimultaneos,
        revelacaoGradualPadrao,
        alteradaEm,
        alteradaPor);
  }

  @Override
  public void salvarRevelacaoGradual(
      boolean revelacaoGradualAtiva,
      boolean cadastroAbertoPadrao,
      int maximoPadrao,
      Instant alteradaEm,
      ContaId alteradaPor) {
    salvar(
        ColunaAlvo.REVELACAO_GRADUAL_ATIVA,
        cadastroAbertoPadrao,
        maximoPadrao,
        revelacaoGradualAtiva,
        alteradaEm,
        alteradaPor);
  }

  private void salvar(
      ColunaAlvo coluna,
      boolean cadastroAberto,
      int maximoSimultaneos,
      boolean revelacaoGradualAtiva,
      Instant alteradaEm,
      ContaId alteradaPor) {
    jdbc.sql(coluna.sqlUpsert)
        .param("aberto", cadastroAberto)
        .param("maximo", maximoSimultaneos)
        .param("revelacaoAtiva", revelacaoGradualAtiva)
        .param("em", OffsetDateTime.ofInstant(alteradaEm, ZoneOffset.UTC))
        .param("por", alteradaPor.valor())
        .update();
  }
}
