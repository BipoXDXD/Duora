package bipotheking.net.duora.conta.infra;

import static java.nio.charset.StandardCharsets.UTF_8;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.jspecify.annotations.Nullable;
import software.amazon.awssdk.core.SdkBytes;
import software.amazon.awssdk.services.textract.TextractClient;
import software.amazon.awssdk.services.textract.model.AnalyzeDocumentRequest;
import software.amazon.awssdk.services.textract.model.AnalyzeDocumentResponse;
import software.amazon.awssdk.services.textract.model.AnalyzeIDDetections;
import software.amazon.awssdk.services.textract.model.AnalyzeIdRequest;
import software.amazon.awssdk.services.textract.model.AnalyzeIdResponse;
import software.amazon.awssdk.services.textract.model.Block;
import software.amazon.awssdk.services.textract.model.BlockType;
import software.amazon.awssdk.services.textract.model.Document;
import software.amazon.awssdk.services.textract.model.IdentityDocument;
import software.amazon.awssdk.services.textract.model.IdentityDocumentField;
import software.amazon.awssdk.services.textract.model.NormalizedValue;

/**
 * Textract em memória: guarda os pedidos de {@code AnalyzeID} e {@code AnalyzeDocument} e responde
 * pelo conteúdo de cada página (o texto dos bytes) com campos/blocos combinados, ou lança a falha
 * combinada. Documento sem nada combinado volta vazio no {@code AnalyzeID} e sem resposta de query
 * no {@code AnalyzeDocument}. Nada sai da JVM; qualquer outra operação cai no {@code
 * UnsupportedOperationException} padrão da interface.
 */
final class TextractFalso implements TextractClient {

  private static final byte[] MAGICO_JPEG = {(byte) 0xFF, (byte) 0xD8, (byte) 0xFF};

  private final Map<String, List<Block>> respostas = new HashMap<>();
  private final Map<String, List<IdentityDocumentField>> camposId = new HashMap<>();
  private final Map<String, List<Block>> blocosId = new HashMap<>();
  private final Map<String, RuntimeException> falhasId = new HashMap<>();
  private final Map<String, RuntimeException> falhas = new HashMap<>();
  private final List<AnalyzeIdRequest> pedidosId = new ArrayList<>();
  private final List<AnalyzeDocumentRequest> pedidos = new ArrayList<>();
  private int blocos;
  private boolean fechado;

  /** Uma query do {@code AnalyzeDocument} responde {@code texto} com essa confiança (0 a 100). */
  TextractFalso respondendo(String documento, String texto, float confianca) {
    respostas
        .computeIfAbsent(documento, d -> new ArrayList<>())
        .add(
            Block.builder()
                .blockType(BlockType.QUERY_RESULT)
                .id("resposta-" + blocos++)
                .text(texto)
                .confidence(confianca)
                .build());
    return this;
  }

  /** Adiciona um bloco {@code LINE} à resposta de {@code AnalyzeDocument} desse documento. */
  TextractFalso respondendoLinha(String documento, String linha) {
    respostas
        .computeIfAbsent(documento, d -> new ArrayList<>())
        .add(
            Block.builder()
                .blockType(BlockType.LINE)
                .id("linha-" + blocos++)
                .text(linha)
                .confidence(99f)
                .build());
    return this;
  }

  /** Programa um campo {@code DATE_OF_BIRTH} no {@code AnalyzeID} para esse documento. */
  TextractFalso respondendoNascimentoId(String documento, @Nullable String texto, float confianca) {
    return respondendoCampoId(documento, "DATE_OF_BIRTH", texto, null, confianca);
  }

  /**
   * Programa um campo {@code DATE_OF_BIRTH} com {@code normalizedValue} no {@code AnalyzeID} para
   * esse documento.
   */
  TextractFalso respondendoNascimentoId(
      String documento,
      @Nullable String texto,
      @Nullable String valorNormalizado,
      float confianca) {
    return respondendoCampoId(documento, "DATE_OF_BIRTH", texto, valorNormalizado, confianca);
  }

  /** Programa um campo {@code MRZ_CODE} no {@code AnalyzeID} para esse documento. */
  TextractFalso respondendoMrzId(String documento, String mrz, float confianca) {
    return respondendoCampoId(documento, "MRZ_CODE", mrz, null, confianca);
  }

  /** Programa um campo arbitrário de {@code AnalyzeID} para esse documento. */
  TextractFalso respondendoCampoId(
      String documento,
      String tipo,
      @Nullable String texto,
      @Nullable String valorNormalizado,
      float confianca) {
    AnalyzeIDDetections.Builder deteccao = AnalyzeIDDetections.builder().confidence(confianca);
    if (texto != null) {
      deteccao.text(texto);
    }
    if (valorNormalizado != null) {
      deteccao.normalizedValue(NormalizedValue.builder().value(valorNormalizado).build());
    }
    camposId
        .computeIfAbsent(documento, d -> new ArrayList<>())
        .add(
            IdentityDocumentField.builder()
                .type(AnalyzeIDDetections.builder().text(tipo).build())
                .valueDetection(deteccao.build())
                .build());
    return this;
  }

  /** Adiciona um bloco {@code LINE} ao {@code IdentityDocument} do {@code AnalyzeID}. */
  TextractFalso respondendoLinhaId(String documento, String linha) {
    blocosId
        .computeIfAbsent(documento, d -> new ArrayList<>())
        .add(
            Block.builder()
                .blockType(BlockType.LINE)
                .id("linha-id-" + blocos++)
                .text(linha)
                .confidence(99f)
                .build());
    return this;
  }

  /** Faz tanto {@code AnalyzeID} quanto {@code AnalyzeDocument} falharem nesse documento. */
  TextractFalso falhando(String documento, RuntimeException falha) {
    falhasId.put(documento, falha);
    falhas.put(documento, falha);
    return this;
  }

  /** Faz apenas {@code AnalyzeDocument} falhar nesse documento (mantendo {@code AnalyzeID}). */
  TextractFalso falhandoNoAnalyzeDocument(String documento, RuntimeException falha) {
    falhas.put(documento, falha);
    return this;
  }

  @Override
  public AnalyzeIdResponse analyzeID(AnalyzeIdRequest pedido) {
    pedidosId.add(pedido);
    List<IdentityDocument> documentos = new ArrayList<>();
    int indice = 0;
    for (Document pagina : pedido.documentPages()) {
      String documento = conteudo(pagina.bytes());
      @Nullable RuntimeException falha = falhasId.get(documento);
      if (falha != null) {
        throw falha;
      }
      List<IdentityDocumentField> campos = camposId.getOrDefault(documento, List.of());
      List<Block> linhas = blocosId.getOrDefault(documento, List.of());
      if (!campos.isEmpty() || !linhas.isEmpty()) {
        documentos.add(
            IdentityDocument.builder()
                .documentIndex(indice)
                .identityDocumentFields(campos)
                .blocks(linhas)
                .build());
      }
      indice++;
    }
    return AnalyzeIdResponse.builder().identityDocuments(documentos).build();
  }

  @Override
  public AnalyzeDocumentResponse analyzeDocument(AnalyzeDocumentRequest pedido) {
    pedidos.add(pedido);
    String documento = conteudo(pedido.document().bytes());
    @Nullable RuntimeException falha = falhas.get(documento);
    if (falha != null) {
      throw falha;
    }
    List<Block> resposta = new ArrayList<>();
    resposta.add(Block.builder().blockType(BlockType.PAGE).id("pagina").build());
    resposta.add(
        Block.builder()
            .blockType(BlockType.LINE)
            .id("linha")
            .text(documento)
            .confidence(99f)
            .build());
    resposta.addAll(respostas.getOrDefault(documento, List.of()));
    return AnalyzeDocumentResponse.builder().blocks(resposta).build();
  }

  /** Os bytes de uma imagem de teste sem o mágico JPEG ({@code FF D8 FF}) que a abre. */
  static String conteudo(SdkBytes bytes) {
    byte[] tudo = bytes.asByteArray();
    return new String(tudo, MAGICO_JPEG.length, tudo.length - MAGICO_JPEG.length, UTF_8);
  }

  /** Imagem de teste: o mágico JPEG seguido do texto que os falsos reconhecem. */
  static byte[] jpeg(String conteudo) {
    byte[] texto = conteudo.getBytes(UTF_8);
    byte[] tudo = Arrays.copyOf(MAGICO_JPEG, MAGICO_JPEG.length + texto.length);
    System.arraycopy(texto, 0, tudo, MAGICO_JPEG.length, texto.length);
    return tudo;
  }

  List<AnalyzeIdRequest> pedidosId() {
    return List.copyOf(pedidosId);
  }

  List<AnalyzeDocumentRequest> pedidos() {
    return List.copyOf(pedidos);
  }

  boolean fechado() {
    return fechado;
  }

  @Override
  public String serviceName() {
    return SERVICE_NAME;
  }

  @Override
  public void close() {
    fechado = true;
  }
}
