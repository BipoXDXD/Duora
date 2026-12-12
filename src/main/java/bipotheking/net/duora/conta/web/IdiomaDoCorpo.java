package bipotheking.net.duora.conta.web;

import bipotheking.net.duora.conta.CodigoIdioma;
import bipotheking.net.duora.nucleo.Idioma;
import bipotheking.net.duora.web.IdiomaDoPedido;
import jakarta.servlet.http.HttpServletRequest;
import org.jspecify.annotations.Nullable;

/**
 * O idioma que a página manda no corpo do aceite: o do texto que a pessoa leu, mesmo que outra aba
 * já tenha trocado o cookie.
 */
final class IdiomaDoCorpo {

  private IdiomaDoCorpo() {}

  static Idioma exigir(@Nullable String codigo) {
    return Idioma.deCodigo(codigo).orElseThrow(CodigoIdioma.IDIOMA_INVALIDO::erro);
  }

  /**
   * A página aberta antes dos dois idiomas não manda o campo. Ela abria em português sem o cookie, e
   * o navegador não contava: é esse o texto que a pessoa leu.
   */
  static Idioma ouDaPaginaAntiga(@Nullable String codigo, HttpServletRequest pedido) {
    return codigo == null
        ? IdiomaDoPedido.doCookie(pedido.getCookies()).orElse(Idioma.PT)
        : exigir(codigo);
  }
}
