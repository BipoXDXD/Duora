package bipotheking.net.duora.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

class MockMvcEmPortuguesTest extends BancoDeTeste {

  @Test
  void pedidoSemIdiomaSaiEmPortugues() throws Exception {
    assertThat(idiomaAceito(get("/api/saude"))).isEqualTo("pt-BR");
  }

  @Test
  void pedidoComIdiomaFicaComoEsta() throws Exception {
    assertThat(idiomaAceito(get("/api/saude").header(HttpHeaders.ACCEPT_LANGUAGE, "en-US")))
        .isEqualTo("en-US");
  }

  private String idiomaAceito(MockHttpServletRequestBuilder pedido) throws Exception {
    return mvc.perform(pedido).andReturn().getRequest().getHeader(HttpHeaders.ACCEPT_LANGUAGE);
  }
}
