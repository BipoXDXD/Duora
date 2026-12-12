package bipotheking.net.duora.e2e;

import static java.nio.charset.StandardCharsets.UTF_8;
import static org.assertj.core.api.Assertions.assertThat;

import bipotheking.net.duora.e2e.NavegadorExtension.Participantes;
import com.microsoft.playwright.Page;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.util.Objects;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

/** O idioma que cada navegador de teste mostra à página e manda ao servidor. */
@ExtendWith(NavegadorExtension.class)
class IdiomaDoNavegadorIT {

  private HttpServer eco;
  private String endereco;

  /** Responde com o Accept-Language recebido. */
  @BeforeEach
  void abrirEco() throws IOException {
    eco = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
    eco.createContext(
        "/",
        troca -> {
          byte[] corpo =
              Objects.requireNonNullElse(
                      troca.getRequestHeaders().getFirst("Accept-Language"), "ausente")
                  .getBytes(UTF_8);
          troca.getResponseHeaders().set("Content-Type", "text/html");
          troca.sendResponseHeaders(200, corpo.length);
          troca.getResponseBody().write(corpo);
          troca.close();
        });
    eco.start();
    endereco = "http://127.0.0.1:" + eco.getAddress().getPort() + "/";
  }

  @AfterEach
  void fecharEco() {
    eco.stop(0);
  }

  @Test
  void contextoSemEscolhaFicaEmPortugues(Participantes participantes) {
    assertIdioma(participantes.novo().page(), "pt-BR");
  }

  @Test
  void celularFicaEmPortugues(Participantes participantes) {
    assertIdioma(participantes.novoCelular().page(), "pt-BR");
  }

  @Test
  void contextoEmInglesFicaEmIngles(Participantes participantes) {
    assertIdioma(participantes.novoEmIngles(page -> {}).page(), "en-US");
  }

  private void assertIdioma(Page page, String idioma) {
    page.navigate(endereco);

    assertThat(page.evaluate("() => navigator.languages[0]")).isEqualTo(idioma);
    assertThat(page.locator("body").innerText()).startsWith(idioma);
    assertThat(page.request().get(endereco).text()).isEqualTo(idioma);
  }
}
