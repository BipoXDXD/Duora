package bipotheking.net.duora.perfil.infra;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import bipotheking.net.duora.web.BancoDeTeste;
import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.simple.JdbcClient;

/**
 * A V145 num esquema próprio, parado na V144 com uma conta já gravada. Os inserts são os da versão
 * anterior, sem as colunas novas: é o que ela continua mandando durante o deploy.
 */
class MigracaoDosIdiomasFaladosTest extends BancoDeTeste {

  private static final String ESQUEMA = "teste_v145";
  private static final String ANTIGA = "00000000-0000-4000-8000-000000000001";
  private static final String NOVA = "00000000-0000-4000-8000-000000000002";

  @Autowired private Flyway flyway;
  @Autowired private HikariDataSource banco;

  private HikariDataSource pool;
  private JdbcClient esquema;

  @BeforeEach
  void pararNaV144() {
    removerEsquema();
    HikariConfig config = new HikariConfig();
    config.setJdbcUrl(banco.getJdbcUrl());
    config.setUsername(banco.getUsername());
    config.setPassword(banco.getPassword());
    config.setMaximumPoolSize(2);
    config.setMinimumIdle(0);
    pool = new HikariDataSource(config);
    migrarAte("144");
    esquema = JdbcClient.create(pool);
    inserirComoAVersaoAnterior(ANTIGA);
  }

  @AfterEach
  void limparEsquema() {
    pool.close();
    removerEsquema();
  }

  @Test
  void contaAntigaFicaComPortuguesEAVersaoAnteriorSegueInserindo() {
    migrarAte("145");
    inserirComoAVersaoAnterior(NOVA);

    assertThat(contar("perfil where fala_portugues and not fala_ingles")).isEqualTo(2);
    assertThat(contar("push_inscricao where fuso is null")).isEqualTo(2);
  }

  @Test
  void perfilSemNenhumIdiomaERecusado() {
    migrarAte("145");

    assertThatThrownBy(
            () -> esquema.sql("update " + ESQUEMA + ".perfil set fala_portugues = false").update())
        .isInstanceOf(DataIntegrityViolationException.class);
  }

  private void migrarAte(String versao) {
    Flyway.configure()
        .configuration(flyway.getConfiguration())
        .dataSource(pool)
        .defaultSchema(ESQUEMA)
        .schemas(ESQUEMA)
        .target(versao)
        .load()
        .migrate();
  }

  private void inserirComoAVersaoAnterior(String conta) {
    esquema
        .sql(
            """
            insert into teste_v145.conta (id, email, estado, data_nascimento, criada_em, ativada_em)
            values (:id::uuid, :id || '@real.duora.invalid', 'ATIVA', '1990-05-10', now(), now())
            """)
        .param("id", conta)
        .update();
    esquema
        .sql(
            """
            insert into teste_v145.perfil (conta_id, apelido, quer_amizade, quer_namoro, bio,
                versao, criado_em, atualizado_em)
            values (:id::uuid, 'Ana', true, false, '', 1, now(), now())
            """)
        .param("id", conta)
        .update();
    esquema
        .sql(
            """
            insert into teste_v145.push_inscricao
                (id, conta_id, endpoint, p256dh, auth, criada_em, atualizada_em)
            values (gen_random_uuid(), :id::uuid, 'https://push.test.invalid/' || :id, 'p', 'a',
                now(), now())
            """)
        .param("id", conta)
        .update();
  }

  private long contar(String deOnde) {
    return esquema.sql("select count(*) from " + ESQUEMA + "." + deOnde).query(Long.class).single();
  }

  private void removerEsquema() {
    jdbc.sql("drop schema if exists " + ESQUEMA + " cascade").update();
  }
}
