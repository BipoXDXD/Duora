package bipotheking.net.duora.web;

import static org.assertj.core.api.Assertions.assertThat;

import bipotheking.net.duora.nucleo.Idioma;
import jakarta.servlet.http.Cookie;
import java.io.IOException;
import java.util.Arrays;
import java.util.List;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.core.io.ClassPathResource;
import org.springframework.http.HttpHeaders;
import org.springframework.mock.web.MockHttpServletRequest;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.DeserializationFeature;
import tools.jackson.databind.json.JsonMapper;

/** O {@code idioma.test.ts} lê a mesma tabela: o site e o servidor escolhem o mesmo idioma. */
class IdiomaDoPedidoTest {

  private final MockHttpServletRequest pedido = new MockHttpServletRequest();

  record Caso(String caso, String cookies, @Nullable String acceptLanguage, String esperado) {

    @Override
    public String toString() {
      return caso;
    }
  }

  static List<Caso> casos() throws IOException {
    JsonMapper json =
        JsonMapper.builder().disable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES).build();
    return json.readValue(
        new ClassPathResource("idioma/escolha.json").getInputStream(),
        new TypeReference<List<Caso>>() {});
  }

  @ParameterizedTest
  @MethodSource("casos")
  void escolheComoOSite(Caso caso) {
    if (!caso.cookies().isEmpty()) {
      pedido.setCookies(
          Arrays.stream(caso.cookies().split("; "))
              .map(par -> par.split("=", 2))
              .map(par -> new Cookie(par[0], par[1]))
              .toArray(Cookie[]::new));
    }
    if (caso.acceptLanguage() != null) {
      pedido.addHeader(HttpHeaders.ACCEPT_LANGUAGE, caso.acceptLanguage());
    }

    assertThat(IdiomaDoPedido.de(pedido).codigo()).isEqualTo(caso.esperado());
  }

  @Test
  void cabecalhoEnormeDaInglesSemErro() {
    pedido.addHeader(HttpHeaders.ACCEPT_LANGUAGE, "xx;q=0.1,".repeat(50_000) + "pt");

    assertThat(IdiomaDoPedido.de(pedido)).isEqualTo(Idioma.EN);
  }

  /** Outra aba já trocou o cookie: a resposta segue o idioma da página que pediu. */
  @ParameterizedTest
  @CsvSource({"pt, PT", "en, EN", "fr, EN", "'', EN"})
  void oIdiomaDaPaginaValeMaisQueOCookie(String daPagina, Idioma esperado) {
    pedido.addHeader(IdiomaDoPedido.CABECALHO, daPagina);
    pedido.setCookies(new Cookie("idioma", "en"));

    assertThat(IdiomaDoPedido.de(pedido)).isEqualTo(esperado);
  }
}
