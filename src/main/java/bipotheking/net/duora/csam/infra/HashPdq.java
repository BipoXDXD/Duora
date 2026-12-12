package bipotheking.net.duora.csam.infra;

import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.Base64;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import javax.imageio.ImageIO;
import org.jspecify.annotations.Nullable;

/**
 * Implementação Java pura do hash perceptual PDQ de 256 bits (algoritmo Facebook ThreatExchange,
 * BSD-3-Clause) com geração das 8 variações diédricas em Base64 padrão (44 caracteres).
 */
final class HashPdq {

  private static final int TAMANHO_DOWNSAMPLE = 64;
  private static final int TAMANHO_DCT = 16;
  private static final int PASSOS_JAROSZ = 2;

  private static final float LUMA_R = 0.299f;
  private static final float LUMA_G = 0.587f;
  private static final float LUMA_B = 0.114f;

  private static final float[][] MATRIZ_DCT = criarMatrizDct();

  /**
   * Calcula até 8 hashes PDQ Base64 distintos (original e simetrias diédricas) a partir de um JPEG
   * local. Lança {@link IOException} para caminho nulo, ausente ou imagem ilegível.
   */
  List<String> gerarHashes(@Nullable Path jpeg) throws IOException {
    if (jpeg == null || !Files.isRegularFile(jpeg)) {
      throw new IOException("Arquivo de imagem ausente ou ilegível");
    }
    BufferedImage imagem;
    try {
      imagem = ImageIO.read(jpeg.toFile());
    } catch (RuntimeException e) {
      throw new IOException("Falha ao decodificar imagem JPEG", e);
    }
    if (imagem == null || imagem.getWidth() <= 0 || imagem.getHeight() <= 0) {
      throw new IOException("Conteúdo de imagem inválido ou não suportado");
    }

    int largura = imagem.getWidth();
    int altura = imagem.getHeight();
    float[] buffer1 = extrairLuma(imagem, largura, altura);
    float[] buffer2 = new float[buffer1.length];

    int janelaLinhas = janelaJarosz(largura, TAMANHO_DOWNSAMPLE);
    int janelaColunas = janelaJarosz(altura, TAMANHO_DOWNSAMPLE);
    jarosz(buffer1, buffer2, altura, largura, janelaLinhas, janelaColunas);

    float[] grade64 = dizimar64x64(buffer1, altura, largura);
    float[][] dctOriginal = dct64Para16(grade64);

    Set<String> unicos = new LinkedHashSet<>(8);
    unicos.add(quantizarParaBase64(dctOriginal));
    unicos.add(quantizarParaBase64(transformarDiedral(dctOriginal, true, false, true))); // rot90
    unicos.add(quantizarParaBase64(transformarDiedral(dctOriginal, false, true, true))); // rot180
    unicos.add(quantizarParaBase64(transformarDiedral(dctOriginal, true, true, false))); // rot270
    unicos.add(quantizarParaBase64(transformarDiedral(dctOriginal, false, false, true))); // flipX
    unicos.add(quantizarParaBase64(transformarDiedral(dctOriginal, false, true, false))); // flipY
    unicos.add(
        quantizarParaBase64(transformarDiedral(dctOriginal, true, false, false))); // flipPlus1
    unicos.add(
        quantizarParaBase64(transformarDiedral(dctOriginal, true, true, true))); // flipMinus1
    return List.copyOf(unicos);
  }

  /** Distância de Hamming em bits entre dois hashes PDQ codificados em Base64 de 32 bytes. */
  static int distanciaHamming(String hashA, String hashB) {
    byte[] a = Base64.getDecoder().decode(hashA);
    byte[] b = Base64.getDecoder().decode(hashB);
    if (a.length != 32 || b.length != 32) {
      throw new IllegalArgumentException("Hashes PDQ devem decodificar para exatamente 32 bytes");
    }
    int distancia = 0;
    for (int i = 0; i < 32; i++) {
      distancia += Integer.bitCount((a[i] ^ b[i]) & 0xFF);
    }
    return distancia;
  }

  private static float[] extrairLuma(BufferedImage imagem, int largura, int altura) {
    int[] pixels = imagem.getRGB(0, 0, largura, altura, null, 0, largura);
    float[] luma = new float[pixels.length];
    for (int i = 0; i < pixels.length; i++) {
      int argb = pixels[i];
      int r = (argb >>> 16) & 0xFF;
      int g = (argb >>> 8) & 0xFF;
      int b = argb & 0xFF;
      luma[i] = LUMA_R * r + LUMA_G * g + LUMA_B * b;
    }
    return luma;
  }

  private static int janelaJarosz(int dimensaoAntiga, int dimensaoNova) {
    return (dimensaoAntiga + 2 * dimensaoNova - 1) / (2 * dimensaoNova);
  }

  private static void jarosz(
      float[] buffer1,
      float[] buffer2,
      int linhas,
      int colunas,
      int janelaLinhas,
      int janelaColunas) {
    for (int passo = 0; passo < PASSOS_JAROSZ; passo++) {
      boxAoLongoDasLinhas(buffer1, buffer2, linhas, colunas, janelaLinhas);
      boxAoLongoDasColunas(buffer2, buffer1, linhas, colunas, janelaColunas);
    }
  }

  private static void boxAoLongoDasLinhas(
      float[] entrada, float[] saida, int linhas, int colunas, int janela) {
    for (int i = 0; i < linhas; i++) {
      box1D(entrada, saida, i * colunas, colunas, 1, janela);
    }
  }

  private static void boxAoLongoDasColunas(
      float[] entrada, float[] saida, int linhas, int colunas, int janela) {
    for (int j = 0; j < colunas; j++) {
      box1D(entrada, saida, j, linhas, colunas, janela);
    }
  }

  private static void box1D(
      float[] entrada, float[] saida, int offset, int comprimento, int passo, int janela) {
    if (janela <= 1) {
      for (int i = 0, idx = offset; i < comprimento; i++, idx += passo) {
        saida[idx] = entrada[idx];
      }
      return;
    }
    int metadeMenor = janela / 2;
    int metadeMaior = janela - metadeMenor;
    int li = offset;
    int ri = offset;
    int oi = offset;
    float soma = 0.0f;
    int tamanhoAtual = 0;

    for (int i = 0; i < metadeMenor; i++) {
      soma += entrada[ri];
      tamanhoAtual++;
      ri += passo;
    }
    for (int i = 0; i < metadeMaior; i++) {
      soma += entrada[ri];
      tamanhoAtual++;
      saida[oi] = soma / tamanhoAtual;
      ri += passo;
      oi += passo;
    }
    for (int i = metadeMaior; i < comprimento - metadeMenor; i++) {
      soma += entrada[ri];
      soma -= entrada[li];
      saida[oi] = soma / tamanhoAtual;
      li += passo;
      ri += passo;
      oi += passo;
    }
    for (int i = comprimento - metadeMenor; i < comprimento; i++) {
      soma -= entrada[li];
      tamanhoAtual--;
      saida[oi] = soma / tamanhoAtual;
      li += passo;
      oi += passo;
    }
  }

  private static float[] dizimar64x64(float[] entrada, int linhas, int colunas) {
    float[] grade = new float[TAMANHO_DOWNSAMPLE * TAMANHO_DOWNSAMPLE];
    for (int i = 0; i < TAMANHO_DOWNSAMPLE; i++) {
      int linhaOrigem = (int) (((i + 0.5) * linhas) / TAMANHO_DOWNSAMPLE);
      for (int j = 0; j < TAMANHO_DOWNSAMPLE; j++) {
        int colunaOrigem = (int) (((j + 0.5) * colunas) / TAMANHO_DOWNSAMPLE);
        grade[i * TAMANHO_DOWNSAMPLE + j] = entrada[linhaOrigem * colunas + colunaOrigem];
      }
    }
    return grade;
  }

  private static float[][] dct64Para16(float[] grade64) {
    float[][] intermediaria = new float[TAMANHO_DCT][TAMANHO_DOWNSAMPLE];
    for (int u = 0; u < TAMANHO_DCT; u++) {
      float[] linhaDct = MATRIZ_DCT[u];
      for (int x = 0; x < TAMANHO_DOWNSAMPLE; x++) {
        float soma = 0.0f;
        for (int y = 0; y < TAMANHO_DOWNSAMPLE; y++) {
          soma += linhaDct[y] * grade64[y * TAMANHO_DOWNSAMPLE + x];
        }
        intermediaria[u][x] = soma;
      }
    }
    float[][] saida = new float[TAMANHO_DCT][TAMANHO_DCT];
    for (int u = 0; u < TAMANHO_DCT; u++) {
      float[] linhaInter = intermediaria[u];
      for (int v = 0; v < TAMANHO_DCT; v++) {
        float[] colDct = MATRIZ_DCT[v];
        float soma = 0.0f;
        for (int x = 0; x < TAMANHO_DOWNSAMPLE; x++) {
          soma += linhaInter[x] * colDct[x];
        }
        saida[u][v] = soma;
      }
    }
    return saida;
  }

  private static float[][] transformarDiedral(
      float[][] dct, boolean transpor, boolean inverterLinhas, boolean inverterColunas) {
    float[][] transformada = new float[TAMANHO_DCT][TAMANHO_DCT];
    for (int u = 0; u < TAMANHO_DCT; u++) {
      float sinalLinha = inverterLinhas && (u & 1) == 0 ? -1.0f : 1.0f;
      for (int v = 0; v < TAMANHO_DCT; v++) {
        float sinalColuna = inverterColunas && (v & 1) == 0 ? -1.0f : 1.0f;
        float valor = transpor ? dct[v][u] : dct[u][v];
        transformada[u][v] = sinalLinha * sinalColuna * valor;
      }
    }
    return transformada;
  }

  private static String quantizarParaBase64(float[][] dct) {
    float[] plano = new float[TAMANHO_DCT * TAMANHO_DCT];
    int idx = 0;
    for (int u = 0; u < TAMANHO_DCT; u++) {
      for (int v = 0; v < TAMANHO_DCT; v++) {
        plano[idx++] = dct[u][v];
      }
    }
    Arrays.sort(plano);
    float mediana = plano[127];

    // Empacota nos mesmos 32 bytes MSB-first do Hash256 do ThreatExchange (w[0]..w[15]).
    byte[] bytes = new byte[32];
    for (int u = 0; u < TAMANHO_DCT; u++) {
      for (int v = 0; v < TAMANHO_DCT; v++) {
        if (dct[u][v] > mediana) {
          int k = u * TAMANHO_DCT + v;
          bytes[31 - (k >>> 3)] |= (byte) (1 << (k & 7));
        }
      }
    }
    return Base64.getEncoder().encodeToString(bytes);
  }

  private static float[][] criarMatrizDct() {
    float[][] matriz = new float[TAMANHO_DCT][TAMANHO_DOWNSAMPLE];
    double escala = Math.sqrt(2.0 / TAMANHO_DOWNSAMPLE);
    for (int i = 0; i < TAMANHO_DCT; i++) {
      for (int j = 0; j < TAMANHO_DOWNSAMPLE; j++) {
        matriz[i][j] =
            (float)
                (escala * Math.cos((Math.PI / (2.0 * TAMANHO_DOWNSAMPLE)) * (i + 1) * (2 * j + 1)));
      }
    }
    return matriz;
  }
}
