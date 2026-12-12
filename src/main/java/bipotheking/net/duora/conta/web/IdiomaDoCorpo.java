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

  /** Página aberta na versão anterior não manda o campo: vale o idioma do pedido. */
  static Idioma ouDoPedido(@Nullable String codigo, HttpServletRequest pedido) {
    return codigo == null ? IdiomaDoPedido.de(pedido) : exigir(codigo);
  }
}
