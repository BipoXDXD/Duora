package bipotheking.net.duora.web;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * As variantes WebP de uma imagem ({@code nitida}, {@code borrada} e opcionalmente {@code suave}) e
 * a cópia da nítida para a moderação, em arquivos temporários. Quem recebe é dono dos arquivos:
 * {@link #close()} apaga todos os temporários presentes (use com try-with-resources depois de
 * guardá-los).
 *
 * @param suave a variante intermediária (80 px → 400 px, σ=2.5), ou {@code null} quando não gerada
 * @param paraModeracao a nítida em JPEG, sem metadados (o Rekognition não lê WebP); nunca guardada
 * @param largura largura da nítida, em pixels
 * @param altura altura da nítida, em pixels
 */
public record ImagemProcessada(
    Path nitida, Path borrada, @Nullable Path suave, Path paraModeracao, int largura, int altura)
    implements AutoCloseable {

  private static final Logger LOG = LoggerFactory.getLogger(ImagemProcessada.class);

  public ImagemProcessada(Path nitida, Path borrada, Path paraModeracao, int largura, int altura) {
    this(nitida, borrada, null, paraModeracao, largura, altura);
  }

  /**
   * Apaga os temporários. Uma falha só vai para o log: a retenção de temporários varre o que
   * sobrar, e uma exceção aqui esconderia a do bloco que usou a imagem.
   */
  @Override
  public void close() {
    for (Path arquivo : new Path[] {nitida, borrada, suave, paraModeracao}) {
      if (arquivo == null) {
        continue;
      }
      try {
        Files.deleteIfExists(arquivo);
      } catch (IOException e) {
        LOG.warn("Não foi possível apagar um temporário de imagem", e);
      }
    }
  }
}
