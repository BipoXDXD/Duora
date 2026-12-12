package bipotheking.net.duora.web;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;

import org.springframework.boot.webmvc.test.autoconfigure.MockMvcBuilderCustomizer;
import org.springframework.http.HttpHeaders;
import org.springframework.stereotype.Component;
import org.springframework.test.web.servlet.setup.ConfigurableMockMvcBuilder;

/**
 * Todo pedido do MockMvc sai de um navegador em português, porque sem cookie e sem {@code
 * Accept-Language} a API responde em inglês. Quem testa outro idioma, ou a falta dele, manda o
 * próprio {@code Accept-Language} (vazio vale como ausente) ou o cookie {@code idioma}.
 */
@Component
class MockMvcEmPortugues implements MockMvcBuilderCustomizer {

  @Override
  public void customize(ConfigurableMockMvcBuilder<?> construtor) {
    construtor.defaultRequest(get("/").header(HttpHeaders.ACCEPT_LANGUAGE, "pt-BR"));
  }
}
