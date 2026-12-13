package bipotheking.net.duora.csam.infra;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import bipotheking.net.duora.csam.ConfiguracaoCsam;
import bipotheking.net.duora.csam.ConfiguracaoCsam.Provedor;
import bipotheking.net.duora.csam.VerificacaoDeCsam;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import java.time.Duration;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.http.converter.autoconfigure.HttpMessageConvertersAutoConfiguration;
import org.springframework.boot.jackson.autoconfigure.JacksonAutoConfiguration;
import org.springframework.boot.restclient.autoconfigure.RestClientAutoConfiguration;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;

/** Testes de subida, fiação condicional e validação de {@link GuardaCsam} e {@link CsamConfig}. */
class GuardaCsamTest {

  private final ApplicationContextRunner contexto =
      new ApplicationContextRunner()
          .withConfiguration(
              AutoConfigurations.of(
                  JacksonAutoConfiguration.class,
                  HttpMessageConvertersAutoConfiguration.class,
                  RestClientAutoConfiguration.class))
          .withUserConfiguration(ComCsam.class);

  @Test
  void provedorNenhumSobeSemCredenciaisERegistraSemVerificacao() {
    contexto
        .withPropertyValues("duora.imagens.csam.provedor=nenhum")
        .run(c -> {
          assertThat(c).hasNotFailed();
          assertThat(c).getBean(VerificacaoDeCsam.class).isInstanceOf(SemVerificacaoDeCsam.class);
        });
  }

  @Test
  void producaoComCadastroAbertoRecusaSemVerificacaoDeCsam() {
    contexto
        .withPropertyValues(
            "spring.profiles.active=prod",
            "duora.cadastro.aberto=true",
            "duora.imagens.csam.provedor=nenhum")
        .run(c ->
            assertThat(c)
                .hasFailed()
                .getFailure()
                .rootCause()
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("duora.imagens.csam.provedor"));
  }

  @Test
  void producaoComCadastroFechadoAceitaSemVerificacaoDeCsam() {
    contexto
        .withPropertyValues(
            "spring.profiles.active=prod",
            "duora.cadastro.aberto=false",
            "duora.imagens.csam.provedor=nenhum")
        .run(c -> {
          assertThat(c).hasNotFailed();
          assertThat(c).getBean(VerificacaoDeCsam.class).isInstanceOf(SemVerificacaoDeCsam.class);
        });
  }

  @Test
  void provedorAusenteRegistraSemVerificacao() {
    contexto.run(c -> {
      assertThat(c).hasNotFailed();
      assertThat(c).getBean(VerificacaoDeCsam.class).isInstanceOf(SemVerificacaoDeCsam.class);
    });
  }

  @Test
  void provedorArachnidComCredenciaisEHttpsRegistraClienteArachnid() {
    contexto
        .withPropertyValues(
            "duora.imagens.csam.provedor=arachnid",
            "duora.imagens.csam.url-base=https://shield.projectarachnid.com",
            "duora.imagens.csam.usuario=duora",
            "duora.imagens.csam.senha=segredo-forte")
        .run(c -> {
          assertThat(c).hasNotFailed();
          assertThat(c)
              .getBean(VerificacaoDeCsam.class)
              .isInstanceOf(VerificacaoDeCsamArachnid.class);
        });
  }

  @ParameterizedTest
  @ValueSource(
      strings = {"http://127.0.0.1:8080", "http://localhost:9090", "https://shield.exemplo.com"})
  void aceitaHttpsEHttpLocalParaTestes(String urlBase) {
    ConfiguracaoCsam config =
        new ConfiguracaoCsam(
            Provedor.ARACHNID,
            urlBase,
            "duora",
            "segredo-forte",
            Duration.ofSeconds(3),
            Duration.ofSeconds(5),
            false);

    assertThatCode(() -> new GuardaCsam(config)).doesNotThrowAnyException();
  }

  @ParameterizedTest
  @ValueSource(
      strings = {
        "http://shield.projectarachnid.com",
        "http://192.168.1.10:8080",
        "https://127.0.0.1:8080",
        "https://169.254.169.254",
        "https://shield.projectarachnid.com/outro",
        "https://shield.projectarachnid.com?q=1",
        "https://user:pass@shield.projectarachnid.com",
        "ftp://shield.projectarachnid.com",
        "https://",
        "nao-eh-url",
        ""
      })
  void rejeitaUrlInvalidaOuHttpNaoLocal(String urlBase) {
    contexto
        .withPropertyValues(
            "duora.imagens.csam.provedor=arachnid",
            "duora.imagens.csam.url-base=" + urlBase,
            "duora.imagens.csam.usuario=duora",
            "duora.imagens.csam.senha=segredo-forte")
        .run(c ->
            assertThat(c)
                .hasFailed()
                .getFailure()
                .rootCause()
                .hasMessageContaining("duora.imagens.csam.url-base"));
  }

  @ParameterizedTest
  @ValueSource(
      strings = {"", "   ", "${CSAM_USUARIO_FALTANDO}", "user:pass", "user\n", "user\r", "user\0"})
  void rejeitaUsuarioInvalidoSemExporValor(String usuario) {
    ConfiguracaoCsam config =
        new ConfiguracaoCsam(
            Provedor.ARACHNID,
            "https://shield.projectarachnid.com",
            usuario,
            "segredo-valido",
            Duration.ofSeconds(3),
            Duration.ofSeconds(5),
            false);

    assertThatThrownBy(() -> new GuardaCsam(config))
        .isInstanceOf(IllegalStateException.class)
        .hasMessageContaining("duora.imagens.csam.usuario");
  }

  @Test
  void rejeitaUsuarioNuloESenhaNula() {
    ConfiguracaoCsam semUsuario =
        new ConfiguracaoCsam(
            Provedor.ARACHNID,
            "https://shield.projectarachnid.com",
            null,
            "segredo-valido",
            Duration.ofSeconds(3),
            Duration.ofSeconds(5),
            false);
    ConfiguracaoCsam semSenha =
        new ConfiguracaoCsam(
            Provedor.ARACHNID,
            "https://shield.projectarachnid.com",
            "duora",
            null,
            Duration.ofSeconds(3),
            Duration.ofSeconds(5),
            false);

    assertThatThrownBy(() -> new GuardaCsam(semUsuario))
        .isInstanceOf(IllegalStateException.class)
        .hasMessageContaining("duora.imagens.csam.usuario");
    assertThatThrownBy(() -> new GuardaCsam(semSenha))
        .isInstanceOf(IllegalStateException.class)
        .hasMessageContaining("duora.imagens.csam.senha");
  }

  @ParameterizedTest
  @ValueSource(strings = {"", "   ", "${CSAM_SENHA_FALTANDO}", "pass\n", "pass\r", "pass\0"})
  void rejeitaSenhaInvalidaSemExporValor(String senha) {
    ConfiguracaoCsam config =
        new ConfiguracaoCsam(
            Provedor.ARACHNID,
            "https://shield.projectarachnid.com",
            "duora",
            senha,
            Duration.ofSeconds(3),
            Duration.ofSeconds(5),
            false);

    var afirmacao =
        assertThatThrownBy(() -> new GuardaCsam(config))
            .isInstanceOf(IllegalStateException.class)
            .hasMessageContaining("duora.imagens.csam.senha");
    String trecho = senha.trim();
    if (!trecho.isEmpty()) {
      afirmacao.hasMessageNotContaining(trecho);
    }
  }

  @Test
  void producaoExigeHostOficialHttpsEVetaFlagDeTeste() {
    ConfiguracaoCsam oficial =
        new ConfiguracaoCsam(
            Provedor.ARACHNID,
            "https://shield.projectarachnid.com",
            "duora",
            "segredo-valido",
            Duration.ofSeconds(3),
            Duration.ofSeconds(5),
            false);
    GuardaCsam.validar(oficial, true);

    ConfiguracaoCsam httpLocal =
        new ConfiguracaoCsam(
            Provedor.ARACHNID,
            "http://127.0.0.1:8080",
            "duora",
            "segredo-valido",
            Duration.ofSeconds(3),
            Duration.ofSeconds(5),
            false);
    ConfiguracaoCsam hostEstranho =
        new ConfiguracaoCsam(
            Provedor.ARACHNID,
            "https://outro.exemplo",
            "duora",
            "segredo-valido",
            Duration.ofSeconds(3),
            Duration.ofSeconds(5),
            false);
    ConfiguracaoCsam comFlagTeste =
        new ConfiguracaoCsam(
            Provedor.ARACHNID,
            "https://shield.projectarachnid.com",
            "duora",
            "segredo-valido",
            Duration.ofSeconds(3),
            Duration.ofSeconds(5),
            true);

    assertThatThrownBy(() -> GuardaCsam.validar(httpLocal, true))
        .isInstanceOf(IllegalStateException.class);
    assertThatThrownBy(() -> GuardaCsam.validar(hostEstranho, true))
        .isInstanceOf(IllegalStateException.class);
    assertThatThrownBy(() -> GuardaCsam.validar(comFlagTeste, true))
        .isInstanceOf(IllegalStateException.class);
  }

  @Configuration(proxyBeanMethods = false)
  @EnableConfigurationProperties(ConfiguracaoCsam.class)
  @Import({CsamConfig.class, SemVerificacaoDeCsam.class, GuardaCsam.class})
  static class ComCsam {

    @Bean
    MeterRegistry meterRegistry() {
      return new SimpleMeterRegistry();
    }
  }
}
