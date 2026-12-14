package bipotheking.net.duora.web;

import java.io.InputStream;
import java.nio.file.Path;

/**
 * Converte uma imagem enviada nas variantes nítida, borrada e suave. Recusa com {@link
 * bipotheking.net.duora.nucleo.ErroDeNegocio}: 413 {@link CodigoWeb#IMAGEM_GRANDE_DEMAIS}, 415
 * {@link CodigoWeb#FORMATO_NAO_SUPORTADO}, 422 {@link CodigoWeb#IMAGEM_INVALIDA} e 503 {@link
 * CodigoWeb#PROCESSAMENTO_INDISPONIVEL}.
 *
 * <p>Pode demorar segundos: chame fora de transação.
 */
public interface ProcessadorDeImagem {

  ImagemProcessada processar(InputStream arquivo);

  /**
   * Deriva um temporário WebP da variante {@link Variante#SUAVE} a partir de uma imagem {@code
   * nitida} já existente no disco. Quem recebe deve apagar o arquivo temporário após guardar.
   */
  default Path gerarSuave(Path origemNitida) {
    throw new UnsupportedOperationException("gerarSuave não suportado");
  }
}
