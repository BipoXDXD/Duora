package bipotheking.net.duora.e2e;

import com.microsoft.playwright.APIRequest;
import com.microsoft.playwright.Browser;
import java.util.HashMap;
import java.util.Map;
import org.jspecify.annotations.Nullable;

/**
 * O idioma dos navegadores de teste, num ponto só. Sem o cookie {@code idioma}, é o navegador que
 * escolhe o idioma do site, e o Playwright se apresenta em inglês americano: todo contexto passa
 * por aqui e fica em português, salvo quando o teste já escolheu outro {@code locale}. O fuso
 * também é fixo: o site mostra horários no da pessoa, e o da CI é UTC.
 */
public final class IdiomaDoNavegador {

  static final String PORTUGUES = "pt-BR";
  static final String INGLES = "en-US";
  private static final String FUSO = "America/Sao_Paulo";
  private static final String CABECALHO = "Accept-Language";

  private IdiomaDoNavegador() {}

  /**
   * Põe o idioma e o fuso nas opções recebidas e as devolve. O cabeçalho vai à parte porque o
   * {@code locale} só vale para as páginas: os pedidos de {@code contexto.request()} sairiam sem
   * {@code Accept-Language}, e a conta criada por eles ficaria em inglês.
   */
  public static Browser.NewContextOptions aplicar(Browser.NewContextOptions opcoes) {
    if (opcoes.locale == null) {
      opcoes.setLocale(PORTUGUES);
    }
    if (opcoes.timezoneId == null) {
      opcoes.setTimezoneId(FUSO);
    }
    return opcoes.setExtraHTTPHeaders(comIdioma(opcoes.extraHTTPHeaders, opcoes.locale));
  }

  /** O mesmo para os pedidos feitos sem navegador. */
  public static APIRequest.NewContextOptions aplicar(APIRequest.NewContextOptions opcoes) {
    return opcoes.setExtraHTTPHeaders(comIdioma(opcoes.extraHTTPHeaders, PORTUGUES));
  }

  private static Map<String, String> comIdioma(
      @Nullable Map<String, String> cabecalhos, String idioma) {
    Map<String, String> todos = new HashMap<>(Map.of(CABECALHO, idioma));
    if (cabecalhos != null) {
      todos.putAll(cabecalhos);
    }
    return todos;
  }
}
