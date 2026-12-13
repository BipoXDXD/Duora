package bipotheking.net.duora.csam.infra;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Base64;
import java.util.Iterator;
import java.util.List;
import javax.imageio.IIOImage;
import javax.imageio.ImageIO;
import javax.imageio.ImageWriteParam;
import javax.imageio.ImageWriter;
import javax.imageio.stream.ImageOutputStream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** Testes unitários do motor PDQ 256-bit e suas 8 variações diédricas. */
class HashPdqTest {

  @TempDir private Path temporarios;

  private final HashPdq hashPdq = new HashPdq();

  @Test
  void imagemSinteticaDeterministicaGeraOitoHashesBase64De44Caracteres() throws IOException {
    BufferedImage imagem = imagemAssimetrica(320, 320);
    Path jpeg = temporarios.resolve("original.jpg");
    gravarJpeg(imagem, jpeg, 0.95f);

    List<String> hashes = hashPdq.gerarHashes(jpeg);

    assertThat(hashes).hasSize(8);
    assertThat(hashes)
        .allSatisfy(hash -> {
          assertThat(hash).hasSize(44);
          byte[] bytes = Base64.getDecoder().decode(hash);
          assertThat(bytes).hasSize(32);
        });
    assertThat(hashPdq.gerarHashes(jpeg)).containsExactlyElementsOf(hashes);
  }

  @Test
  void estabilidadeSobRecompressaoJpegLeve() throws IOException {
    BufferedImage imagem = imagemAssimetrica(320, 320);
    Path altaQualidade = temporarios.resolve("alta.jpg");
    Path baixaQualidade = temporarios.resolve("baixa.jpg");
    gravarJpeg(imagem, altaQualidade, 0.96f);
    gravarJpeg(imagem, baixaQualidade, 0.65f);

    String hashAlta = hashPdq.gerarHashes(altaQualidade).getFirst();
    String hashBaixa = hashPdq.gerarHashes(baixaQualidade).getFirst();

    assertThat(HashPdq.distanciaHamming(hashAlta, hashBaixa)).isLessThanOrEqualTo(16);
  }

  @Test
  void invarianciaDiedricaParaRotacoesEEspelhamentos() throws IOException {
    BufferedImage original = imagemAssimetrica(320, 320);
    Path arquivoOriginal = temporarios.resolve("base.jpg");
    gravarJpeg(original, arquivoOriginal, 0.98f);
    List<String> hashesOriginais = hashPdq.gerarHashes(arquivoOriginal);

    List<BufferedImage> variantes =
        List.of(
            rotacionar90(original),
            rotacionar180(original),
            rotacionar270(original),
            espelharHorizontal(original),
            espelharVertical(original),
            transpor(original),
            antitranspor(original));

    for (int i = 0; i < variantes.size(); i++) {
      Path arquivoVariante = temporarios.resolve("variante-" + i + ".jpg");
      gravarJpeg(variantes.get(i), arquivoVariante, 0.98f);
      List<String> hashesVariante = hashPdq.gerarHashes(arquivoVariante);
      assertThat(hashesVariante)
          .as("variante %d deve compartilhar ao menos um hash exato com a original", i)
          .anySatisfy(h -> assertThat(hashesOriginais).contains(h));
    }
  }

  @Test
  void arquivoNuloInexistenteVazioOuCorrompidoFalhaExplicitamente() throws IOException {
    Path inexistente = temporarios.resolve("nao-existe.jpg");
    Path vazio = temporarios.resolve("vazio.jpg");
    Files.write(vazio, new byte[0]);
    Path corrompido = temporarios.resolve("corrompido.jpg");
    Files.writeString(corrompido, "nao-eh-um-jpeg-valido");

    assertThatThrownBy(() -> hashPdq.gerarHashes(null)).isInstanceOf(IOException.class);
    assertThatThrownBy(() -> hashPdq.gerarHashes(inexistente)).isInstanceOf(IOException.class);
    assertThatThrownBy(() -> hashPdq.gerarHashes(vazio)).isInstanceOf(IOException.class);
    assertThatThrownBy(() -> hashPdq.gerarHashes(corrompido)).isInstanceOf(IOException.class);
  }

  @Test
  void vetorDouradoIndependenteBateComBase64Oficial() throws IOException {
    BufferedImage imagem = new BufferedImage(128, 128, BufferedImage.TYPE_INT_RGB);
    for (int y = 0; y < 128; y++) {
      int by = y / 8;
      for (int x = 0; x < 128; x++) {
        int bx = x / 8;
        int m = (bx * 73 + by * 151 + bx * by * 37 + bx * bx * 19) & 0xFF;
        int r = (m * 193 + 31) & 0xFF;
        int g = (m * 127 + bx * 17) & 0xFF;
        int b = (m * 89 + by * 23) & 0xFF;
        imagem.setRGB(x, y, (r << 16) | (g << 8) | b);
      }
    }
    Path png = temporarios.resolve("vetor-dourado.png");
    ImageIO.write(imagem, "png", png.toFile());

    List<String> hashes = hashPdq.gerarHashes(png);

    assertThat(hashes.getFirst()).isEqualTo("//+gW6SSuQyV2Otp4YTUEKDM53q1lJBQ8AXKldm/kcc=");
  }

  /**
   * Padrão determinístico em blocos de 16 px com energia em todas as frequências e sem simetria.
   */
  private static BufferedImage imagemAssimetrica(int largura, int altura) {
    BufferedImage imagem = new BufferedImage(largura, altura, BufferedImage.TYPE_INT_RGB);
    for (int y = 0; y < altura; y++) {
      int by = y / 16;
      for (int x = 0; x < largura; x++) {
        int bx = x / 16;
        int mistura = (bx * 73 + by * 151 + bx * by * 37 + bx * bx * 19) & 0xFF;
        int r = limitar((mistura * 193 + 31) & 0xFF);
        int g = limitar((mistura * 127 + bx * 17) & 0xFF);
        int b = limitar((mistura * 89 + by * 23) & 0xFF);
        imagem.setRGB(x, y, (r << 16) | (g << 8) | b);
      }
    }
    return imagem;
  }

  private static int limitar(int canal) {
    return Math.max(0, Math.min(255, canal));
  }

  private static BufferedImage rotacionar90(BufferedImage origem) {
    int w = origem.getWidth();
    int h = origem.getHeight();
    BufferedImage destino = new BufferedImage(h, w, BufferedImage.TYPE_INT_RGB);
    for (int y = 0; y < h; y++) {
      for (int x = 0; x < w; x++) {
        destino.setRGB(h - 1 - y, x, origem.getRGB(x, y));
      }
    }
    return destino;
  }

  private static BufferedImage rotacionar180(BufferedImage origem) {
    int w = origem.getWidth();
    int h = origem.getHeight();
    BufferedImage destino = new BufferedImage(w, h, BufferedImage.TYPE_INT_RGB);
    for (int y = 0; y < h; y++) {
      for (int x = 0; x < w; x++) {
        destino.setRGB(w - 1 - x, h - 1 - y, origem.getRGB(x, y));
      }
    }
    return destino;
  }

  private static BufferedImage rotacionar270(BufferedImage origem) {
    int w = origem.getWidth();
    int h = origem.getHeight();
    BufferedImage destino = new BufferedImage(h, w, BufferedImage.TYPE_INT_RGB);
    for (int y = 0; y < h; y++) {
      for (int x = 0; x < w; x++) {
        destino.setRGB(y, w - 1 - x, origem.getRGB(x, y));
      }
    }
    return destino;
  }

  private static BufferedImage espelharHorizontal(BufferedImage origem) {
    int w = origem.getWidth();
    int h = origem.getHeight();
    BufferedImage destino = new BufferedImage(w, h, BufferedImage.TYPE_INT_RGB);
    for (int y = 0; y < h; y++) {
      for (int x = 0; x < w; x++) {
        destino.setRGB(w - 1 - x, y, origem.getRGB(x, y));
      }
    }
    return destino;
  }

  private static BufferedImage espelharVertical(BufferedImage origem) {
    int w = origem.getWidth();
    int h = origem.getHeight();
    BufferedImage destino = new BufferedImage(w, h, BufferedImage.TYPE_INT_RGB);
    for (int y = 0; y < h; y++) {
      for (int x = 0; x < w; x++) {
        destino.setRGB(x, h - 1 - y, origem.getRGB(x, y));
      }
    }
    return destino;
  }

  private static BufferedImage transpor(BufferedImage origem) {
    int w = origem.getWidth();
    int h = origem.getHeight();
    BufferedImage destino = new BufferedImage(h, w, BufferedImage.TYPE_INT_RGB);
    for (int y = 0; y < h; y++) {
      for (int x = 0; x < w; x++) {
        destino.setRGB(y, x, origem.getRGB(x, y));
      }
    }
    return destino;
  }

  private static BufferedImage antitranspor(BufferedImage origem) {
    int w = origem.getWidth();
    int h = origem.getHeight();
    BufferedImage destino = new BufferedImage(h, w, BufferedImage.TYPE_INT_RGB);
    for (int y = 0; y < h; y++) {
      for (int x = 0; x < w; x++) {
        destino.setRGB(h - 1 - y, w - 1 - x, origem.getRGB(x, y));
      }
    }
    return destino;
  }

  private static void gravarJpeg(BufferedImage imagem, Path destino, float qualidade)
      throws IOException {
    Iterator<ImageWriter> escritores = ImageIO.getImageWritersByFormatName("jpg");
    ImageWriter escritor = escritores.next();
    try (ImageOutputStream saida = ImageIO.createImageOutputStream(destino.toFile())) {
      escritor.setOutput(saida);
      ImageWriteParam params = escritor.getDefaultWriteParam();
      params.setCompressionMode(ImageWriteParam.MODE_EXPLICIT);
      params.setCompressionQuality(qualidade);
      escritor.write(null, new IIOImage(imagem, null, null), params);
    } finally {
      escritor.dispose();
    }
  }
}
