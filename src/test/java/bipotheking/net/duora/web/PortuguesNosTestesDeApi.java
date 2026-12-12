package bipotheking.net.duora.web;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;

import org.springframework.boot.webmvc.test.autoconfigure.MockMvcBuilderCustomizer;
import org.springframework.http.HttpHeaders;
import org.springframework.stereotype.Component;
import org.springframework.test.web.servlet.setup.ConfigurableMockMvcBuilder;

/**
 * Os testes de API conferem as frases em português: todo pedido do MockMvc sai de um navegador em
 * português. O teste em inglês manda o cookie {@code idioma}, que vale mais.
 */
@Component
class PortuguesNosTestesDeApi implements MockMvcBuilderCustomizer {

  @Override
  public void customize(ConfigurableMockMvcBuilder<?> construtor) {
    construtor.defaultRequest(get("/").header(HttpHeaders.ACCEPT_LANGUAGE, "pt-BR"));
  }
}
