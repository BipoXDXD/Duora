package bipotheking.net.duora.conta.web;

import bipotheking.net.duora.conta.CodigoCadastro;
import bipotheking.net.duora.conta.ContaAtual;
import bipotheking.net.duora.conta.ContaId;
import bipotheking.net.duora.conta.DesfechoDaVerificacao;
import bipotheking.net.duora.conta.VerificacaoPorDocumento;
import bipotheking.net.duora.conta.dominio.ResultadoDaVerificacao;
import bipotheking.net.duora.conta.dominio.TipoDeDocumento;
import bipotheking.net.duora.nucleo.ErroDeNegocio;
import bipotheking.net.duora.web.CodigoWeb;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.Locale;
import org.jspecify.annotations.Nullable;
import org.springframework.http.HttpHeaders;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

/**
 * Envio do documento na faixa de dúvida: {@code sessaoId} da sessão {@code DOCUMENTO}, tipo
 * opcional ({@code PASSAPORTE} ou {@code IDENTIDADE}, padrão {@code IDENTIDADE}), frente e verso
 * opcional (exigido para identidade e recusado quando não vazio para passaporte) num {@code
 * multipart/form-data}. O multipart só é lido quando os parâmetros são resolvidos, depois de o
 * {@link ExigeSessao} conferir a sessão; as imagens ficam em memória e não saem desta requisição.
 */
@RestController
@RequestMapping("/api/conta/verificacao")
class DocumentoController {

  private static final String MENSAGEM_REQUISICAO_INVALIDA =
      "A requisição veio incompleta ou com um valor inválido.";

  private final VerificacaoPorDocumento verificacao;
  private final CookieSessao cookie;

  DocumentoController(VerificacaoPorDocumento verificacao, CookieSessao cookie) {
    this.verificacao = verificacao;
    this.cookie = cookie;
  }

  /**
   * Menor de idade recebe 422 com o cookie expirado: a conta já foi excluída e as sessões,
   * revogadas. O {@code setHeader} substitui um cookie que a renovação acabou de reemitir. Sem
   * {@code consumes}: outro {@code Content-Type} daria 415 no mapeamento, antes do 401 da sessão.
   */
  @PostMapping("/documento")
  DesfechoDaVerificacao enviar(
      @ContaAtual(cadastroConcluido = false) ContaId conta,
      @RequestParam String sessaoId,
      @RequestParam(required = false) @Nullable String tipo,
      @RequestPart MultipartFile frente,
      @RequestPart(required = false) @Nullable MultipartFile verso,
      HttpServletResponse response)
      throws IOException {
    TipoDeDocumento tipoDocumento = parseTipo(tipo);
    byte @Nullable [] versoBytes = validarEExtrairVerso(tipoDocumento, verso);
    DesfechoDaVerificacao desfecho =
        verificacao.concluir(conta, sessaoId, tipoDocumento, frente.getBytes(), versoBytes);
    if (desfecho.resultado() == ResultadoDaVerificacao.RECUSADA) {
      response.setHeader(HttpHeaders.SET_COOKIE, cookie.expirar());
      throw CodigoCadastro.MENOR_DE_IDADE.erro();
    }
    return desfecho;
  }

  private static TipoDeDocumento parseTipo(@Nullable String tipo) {
    if (tipo == null) {
      return TipoDeDocumento.IDENTIDADE;
    }
    return switch (tipo.trim().toUpperCase(Locale.ROOT)) {
      case "PASSAPORTE" -> TipoDeDocumento.PASSAPORTE;
      case "IDENTIDADE" -> TipoDeDocumento.IDENTIDADE;
      default -> throw requisicaoInvalida();
    };
  }

  private static byte @Nullable [] validarEExtrairVerso(
      TipoDeDocumento tipo, @Nullable MultipartFile verso) throws IOException {
    boolean temVerso = verso != null && !verso.isEmpty();
    if (tipo.exigeVerso()) {
      if (!temVerso) {
        throw requisicaoInvalida();
      }
      return verso.getBytes();
    }
    if (temVerso) {
      throw requisicaoInvalida();
    }
    return null;
  }

  private static ErroDeNegocio requisicaoInvalida() {
    return new ErroDeNegocio(CodigoWeb.REQUISICAO_INVALIDA, MENSAGEM_REQUISICAO_INVALIDA);
  }
}
