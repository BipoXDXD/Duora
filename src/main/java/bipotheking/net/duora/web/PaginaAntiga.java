package bipotheking.net.duora.web;

import jakarta.servlet.http.HttpServletRequest;
import java.util.Collection;
import java.util.List;
import org.springframework.stereotype.Component;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ObjectNode;

/**
 * A página aberta antes dos dois idiomas recusa a resposta com chave que ela não conhece: entraria
 * na fila e diria que falhou. Ela não manda o cabeçalho do idioma, e recebe o corpo sem as chaves
 * novas. Vale até a aba ser recarregada.
 */
@Component
public class PaginaAntiga {

  private final JsonMapper json;

  PaginaAntiga(JsonMapper json) {
    this.json = json;
  }

  /** O próprio {@code corpo} ou, para a página antiga, a cópia dele sem as {@code chavesNovas}. */
  public Object corpoPara(HttpServletRequest pedido, Object corpo, String... chavesNovas) {
    if (pedido.getHeader(IdiomaDoPedido.CABECALHO) != null) {
      return corpo;
    }
    ObjectNode copia = json.valueToTree(corpo);
    Collection<String> novas = List.of(chavesNovas);
    copia.remove(novas);
    return copia;
  }
}
