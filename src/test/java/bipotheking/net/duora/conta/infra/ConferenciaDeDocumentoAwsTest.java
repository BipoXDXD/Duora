package bipotheking.net.duora.conta.infra;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.catchThrowableOfType;

import bipotheking.net.duora.conta.dominio.FornecedorIndisponivel;
import bipotheking.net.duora.conta.dominio.Imagem;
import bipotheking.net.duora.conta.dominio.ResultadoDoDocumento;
import bipotheking.net.duora.conta.dominio.TipoDeDocumento;
import io.micrometer.core.instrument.Timer;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Stream;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import software.amazon.awssdk.awscore.exception.AwsErrorDetails;
import software.amazon.awssdk.awscore.exception.AwsServiceException;
import software.amazon.awssdk.core.exception.ApiCallTimeoutException;
import software.amazon.awssdk.core.exception.SdkClientException;
import software.amazon.awssdk.services.rekognition.RekognitionClient;
import software.amazon.awssdk.services.rekognition.model.CompareFacesRequest;
import software.amazon.awssdk.services.rekognition.model.CompareFacesResponse;
import software.amazon.awssdk.services.rekognition.model.ImageTooLargeException;
import software.amazon.awssdk.services.rekognition.model.InvalidImageFormatException;
import software.amazon.awssdk.services.rekognition.model.InvalidParameterException;
import software.amazon.awssdk.services.rekognition.model.RekognitionException;
import software.amazon.awssdk.services.textract.model.AccessDeniedException;
import software.amazon.awssdk.services.textract.model.AnalyzeDocumentRequest;
import software.amazon.awssdk.services.textract.model.AnalyzeIdRequest;
import software.amazon.awssdk.services.textract.model.BadDocumentException;
import software.amazon.awssdk.services.textract.model.DocumentTooLargeException;
import software.amazon.awssdk.services.textract.model.FeatureType;
import software.amazon.awssdk.services.textract.model.InternalServerErrorException;
import software.amazon.awssdk.services.textract.model.ProvisionedThroughputExceededException;
import software.amazon.awssdk.services.textract.model.Query;
import software.amazon.awssdk.services.textract.model.ThrottlingException;
import software.amazon.awssdk.services.textract.model.UnsupportedDocumentException;

/**
 * A conferência na AWS contra o {@link TextractFalso} e o {@link RekognitionFalso}: o caminho
 * principal via {@code AnalyzeID} (MRZ com precedência, {@code DATE_OF_BIRTH} preservando
 * ambiguidade antes do {@code normalizedValue}), o fallback para {@code AnalyzeDocument} ({@code
 * QUERIES} e MRZ), o {@code CompareFaces} com fallback no verso apenas quando a frente não traz
 * rosto, o que vira não reconhecido, o que vira {@link FornecedorIndisponivel}, as métricas e o que
 * nunca vai para o log. Nada vai à AWS.
 */
@ExtendWith(OutputCaptureExtension.class)
class ConferenciaDeDocumentoAwsTest {

  private static final String FRENTE = "frente-de-teste";
  private static final String VERSO = "verso-de-teste";
  private static final String SELFIE = "selfie-de-teste";
  private static final String NASCIMENTO = "25/05/1990";
  private static final ZoneId FUSO = ZoneId.of("America/Sao_Paulo");
  private static final LocalDate DATA = LocalDate.of(1990, 5, 25);

  private static final String MRZ_TD3 =
      "P<UTOERIKSSON<<ANNA<MARIA<<<<<<<<<<<<<<<<<<<\n"
          + "L898902C36UTO9005042F3012316<<<<<<<<<<<<<<<2";
  private static final String MRZ_TD1_LINHA_1 = "IDUTO1234567897<<<<<<<<<<<<<<<";
  private static final String MRZ_TD1_LINHA_2 = "9005042M3012316UTO<<<<<<<<<<<0";
  private static final String MRZ_TD1_LINHA_3 = "ERIKSSON<<ANNA<<<<<<<<<<<<<<<<";

  private final TextractFalso textract = new TextractFalso();
  private final RekognitionFalso rekognition = RekognitionFalso.paraComparar();
  private final SimpleMeterRegistry metricas = new SimpleMeterRegistry();

  @Test
  void passaporteEnviaApenasAFrenteNoAnalyzeIdSemChamarAnalyzeDocument() {
    textract.respondendoMrzId(FRENTE, MRZ_TD3, 99f);
    rekognition.comparando(96f);

    ResultadoDoDocumento resultado = conferirPassaporte();

    assertThat(resultado.documentoAceito()).isTrue();
    assertThat(resultado.datasDeNascimento()).containsExactly(LocalDate.of(1990, 5, 4));
    assertThat(resultado.rostoConfere()).isTrue();
    assertThat(textract.pedidosId()).hasSize(1);
    AnalyzeIdRequest pedidoId = textract.pedidosId().getFirst();
    assertThat(pedidoId.documentPages())
        .hasSize(1)
        .allSatisfy(p -> assertThat(p.s3Object()).isNull());
    assertThat(TextractFalso.conteudo(pedidoId.documentPages().getFirst().bytes()))
        .isEqualTo(FRENTE);
    assertThat(textract.pedidos()).isEmpty();
  }

  @Test
  void identidadeEnviaFrenteEVersoNoAnalyzeId() {
    textract.respondendoNascimentoId(FRENTE, NASCIMENTO, 98f);
    rekognition.comparando(95f);

    ResultadoDoDocumento resultado = conferir();

    assertThat(resultado.documentoAceito()).isTrue();
    assertThat(resultado.datasDeNascimento()).containsExactly(DATA);
    assertThat(resultado.rostoConfere()).isTrue();
    assertThat(textract.pedidosId()).hasSize(1);
    AnalyzeIdRequest pedidoId = textract.pedidosId().getFirst();
    assertThat(pedidoId.documentPages())
        .extracting(p -> TextractFalso.conteudo(p.bytes()))
        .containsExactly(FRENTE, VERSO);
    assertThat(pedidoId.documentPages()).allSatisfy(p -> assertThat(p.s3Object()).isNull());
    assertThat(textract.pedidos()).isEmpty();
  }

  @Test
  void mrzTemPrecedenciaSobreDateOfBirthNoAnalyzeId() {
    textract
        .respondendoNascimentoId(FRENTE, "04/05/1990", "1990-04-05T00:00:00", 99f)
        .respondendoMrzId(FRENTE, MRZ_TD3, 95f);
    rekognition.comparando(95f);

    ResultadoDoDocumento resultado = conferirPassaporte();

    assertThat(resultado.documentoAceito()).isTrue();
    assertThat(resultado.datasDeNascimento()).containsExactly(LocalDate.of(1990, 5, 4));
    assertThat(resultado.dataDeNascimento()).contains(LocalDate.of(1990, 5, 4));
  }

  @Test
  void mrzEmLinhasDoVersoTemPrecedenciaSobreDateOfBirthDaFrente() {
    textract
        .respondendoNascimentoId(FRENTE, "04/05/1990", "1990-04-05T00:00:00", 99f)
        .respondendoLinhaId(VERSO, MRZ_TD1_LINHA_1)
        .respondendoLinhaId(VERSO, MRZ_TD1_LINHA_2)
        .respondendoLinhaId(VERSO, MRZ_TD1_LINHA_3);
    rekognition.comparando(95f);

    ResultadoDoDocumento resultado = conferir();

    assertThat(resultado.datasDeNascimento()).containsExactly(LocalDate.of(1990, 5, 4));
  }

  @Test
  void dateOfBirthAmbiguaPreservaDuasDatasMesmoComNormalizedValue() {
    textract.respondendoNascimentoId(FRENTE, "04/05/1990", "1990-04-05T00:00:00", 98f);
    rekognition.comparando(95f);

    ResultadoDoDocumento resultado = conferir();

    assertThat(resultado.documentoAceito()).isTrue();
    assertThat(resultado.datasDeNascimento())
        .containsExactly(LocalDate.of(1990, 5, 4), LocalDate.of(1990, 4, 5));
    assertThat(resultado.dataDeNascimento()).isEmpty();
    assertThat(resultado.rostoConfere()).isTrue();
  }

  @Test
  void dateOfBirthRecorreAoNormalizedValueQuandoTextoEstaIlegivelOuVazio() {
    textract
        .respondendoNascimentoId(FRENTE, "ilegível", "1990-04-05T00:00:00", 92f)
        .respondendoNascimentoId(VERSO, "", "1991-06-11T00:00:00", 85f);
    rekognition.comparando(95f);

    ResultadoDoDocumento resultado = conferir();

    assertThat(resultado.documentoAceito()).isTrue();
    assertThat(resultado.datasDeNascimento()).containsExactly(LocalDate.of(1990, 4, 5));
  }

  @Test
  void dateOfBirthAbaixoDaConfiancaMinimaNaoValeECaiParaFallback() {
    textract
        .respondendoNascimentoId(
            FRENTE,
            NASCIMENTO,
            "1990-05-25T00:00:00",
            ConferenciaDeDocumentoAws.CONFIANCA_MINIMA - 0.1f)
        .respondendo(FRENTE, "21/06/1991", 95f);
    rekognition.comparando(95f);

    ResultadoDoDocumento resultado = conferir();

    assertThat(resultado.datasDeNascimento()).containsExactly(LocalDate.of(1991, 6, 21));
    assertThat(textract.pedidos()).hasSize(1);
  }

  @Test
  void fallbackAnalyzeDocumentUsaLinhasMrzAntesDeQueries() {
    textract
        .respondendoLinha(FRENTE, MRZ_TD1_LINHA_1)
        .respondendoLinha(FRENTE, MRZ_TD1_LINHA_2)
        .respondendoLinha(FRENTE, MRZ_TD1_LINHA_3)
        .respondendo(FRENTE, "04/05/1990", 99f);
    rekognition.comparando(95f);

    ResultadoDoDocumento resultado = conferir();

    assertThat(resultado.datasDeNascimento()).containsExactly(LocalDate.of(1990, 5, 4));
  }

  @Test
  void aprovaComDataLegivelERostoQueConfere() {
    textract.respondendo(FRENTE, NASCIMENTO, 99f);
    rekognition.comparando(97f);

    ResultadoDoDocumento resultado = conferir();

    assertThat(resultado.documentoAceito()).isTrue();
    assertThat(resultado.dataDeNascimento()).contains(DATA);
    assertThat(resultado.rostoConfere()).isTrue();
  }

  @Test
  void perguntaANascimentoComQueriesEBytesInlineNoFallback() {
    textract.respondendo(FRENTE, NASCIMENTO, 99f);

    conferir();

    assertThat(textract.pedidosId()).hasSize(1);
    AnalyzeDocumentRequest pedido = textract.pedidos().getFirst();
    assertThat(pedido.featureTypes()).containsExactly(FeatureType.QUERIES);
    assertThat(pedido.queriesConfig().queries())
        .extracting(Query::text)
        .containsExactly("Qual é a data de nascimento?", "Date of birth?");
    assertThat(TextractFalso.conteudo(pedido.document().bytes())).isEqualTo(FRENTE);
    assertThat(pedido.document().s3Object()).isNull();
  }

  @Test
  void comparaAFrenteComASelfiePeloLimiar() {
    textract.respondendoNascimentoId(FRENTE, NASCIMENTO, 99f);

    conferir();

    CompareFacesRequest pedido = rekognition.pedidosDeCompareFaces().getFirst();
    assertThat(TextractFalso.conteudo(pedido.sourceImage().bytes())).isEqualTo(FRENTE);
    assertThat(TextractFalso.conteudo(pedido.targetImage().bytes())).isEqualTo(SELFIE);
    assertThat(pedido.sourceImage().s3Object()).isNull();
    assertThat(pedido.targetImage().s3Object()).isNull();
    assertThat(pedido.similarityThreshold())
        .isEqualTo(ConferenciaDeDocumentoAws.LIMIAR_DE_SEMELHANCA)
        .isEqualTo(90f);
  }

  @Test
  void recusaORostoQuandoNaoConfereENaoTentaVerso() {
    textract.respondendoNascimentoId(FRENTE, NASCIMENTO, 99f);

    ResultadoDoDocumento resultado = conferir();

    assertThat(resultado.documentoAceito()).isTrue();
    assertThat(resultado.dataDeNascimento()).contains(DATA);
    assertThat(resultado.rostoConfere()).isFalse();
    assertThat(rekognition.pedidosDeCompareFaces()).hasSize(1);
    assertThat(
            TextractFalso.conteudo(
                rekognition.pedidosDeCompareFaces().getFirst().sourceImage().bytes()))
        .isEqualTo(FRENTE);
  }

  @Test
  void semelhancaAbaixoDoLimiarNaoConfereENaoTentaVerso() {
    textract.respondendoNascimentoId(FRENTE, NASCIMENTO, 99f);
    rekognition.comparando(89.9f);

    assertThat(conferir().rostoConfere()).isFalse();
    assertThat(rekognition.pedidosDeCompareFaces()).hasSize(1);
  }

  @Test
  void comparaOVersoComASelfieQuandoFrenteNaoTemRosto() {
    textract.respondendoNascimentoId(FRENTE, NASCIMENTO, 99f);
    rekognition.comparando(95f);
    RekognitionPorOrigem rekognitionComFallback =
        new RekognitionPorOrigem(rekognition)
            .falhandoNaOrigem(
                FRENTE,
                erro(InvalidParameterException.builder(), 400, "InvalidParameterException"));

    ResultadoDoDocumento resultado =
        new ConferenciaDeDocumentoAws(
                textract, rekognitionComFallback, new MedicaoDeFornecedor(metricas))
            .conferir(
                TipoDeDocumento.IDENTIDADE,
                imagem(FRENTE),
                Optional.of(imagem(VERSO)),
                imagem(SELFIE));

    assertThat(resultado.documentoAceito()).isTrue();
    assertThat(resultado.rostoConfere()).isTrue();
    assertThat(rekognition.pedidosDeCompareFaces())
        .extracting(p -> TextractFalso.conteudo(p.sourceImage().bytes()))
        .containsExactly(FRENTE, VERSO);
  }

  @Test
  void passaporteSemRostoNaFrenteFazApenasUmaChamadaNoRekognition() {
    textract.respondendoMrzId(FRENTE, MRZ_TD3, 99f);
    rekognition.falhandoNoCompareFaces(
        erro(InvalidParameterException.builder(), 400, "InvalidParameterException"));

    ResultadoDoDocumento resultado = conferirPassaporte();

    assertThat(resultado.documentoAceito()).isTrue();
    assertThat(resultado.rostoConfere()).isFalse();
    assertThat(rekognition.pedidosDeCompareFaces()).hasSize(1);
  }

  @Test
  void erroDeServicoNoVersoDoCompareFacesViraIndisponivel() {
    textract.respondendoNascimentoId(FRENTE, NASCIMENTO, 99f);
    RekognitionPorOrigem rekognitionComFalhaNoVerso =
        new RekognitionPorOrigem(rekognition)
            .falhandoNaOrigem(
                FRENTE, erro(InvalidParameterException.builder(), 400, "InvalidParameterException"))
            .falhandoNaOrigem(
                VERSO,
                erro(
                    software.amazon.awssdk.services.rekognition.model.ThrottlingException.builder(),
                    400,
                    "ThrottlingException"));

    FornecedorIndisponivel lancada =
        catchThrowableOfType(
            FornecedorIndisponivel.class,
            () ->
                new ConferenciaDeDocumentoAws(
                        textract, rekognitionComFalhaNoVerso, new MedicaoDeFornecedor(metricas))
                    .conferir(
                        TipoDeDocumento.IDENTIDADE,
                        imagem(FRENTE),
                        Optional.of(imagem(VERSO)),
                        imagem(SELFIE)));

    assertThat(lancada).hasMessage("AWS indisponível em rosto").hasNoCause();
  }

  /** Sem rosto no documento, o {@code CompareFaces} responde {@code InvalidParameterException}. */
  @ParameterizedTest
  @MethodSource("imagensQueORekognitionRecusa")
  void semRostoNoDocumentoNaoConfere(RekognitionException recusa, CapturedOutput saida) {
    textract.respondendo(FRENTE, NASCIMENTO, 99f);
    rekognition.falhandoNoCompareFaces(recusa);

    ResultadoDoDocumento resultado = conferir();

    assertThat(resultado.documentoAceito()).isTrue();
    assertThat(resultado.rostoConfere()).isFalse();
    assertThat(saida).contains("rosto não confere");
  }

  /** Pedido nosso malformado também chega como InvalidParameter: precisa aparecer no alerta. */
  @Test
  void semRostoLogaEmWarn(CapturedOutput saida) {
    textract.respondendo(FRENTE, NASCIMENTO, 99f);
    rekognition.falhandoNoCompareFaces(
        erro(InvalidParameterException.builder(), 400, "InvalidParameterException"));

    conferir();

    assertThat(saida.getAll().lines().filter(l -> l.contains("rosto não confere")))
        .singleElement()
        .asString()
        .contains("WARN")
        .contains("InvalidParameterException")
        .doesNotContain(NASCIMENTO, SELFIE, FRENTE, VERSO);
  }

  static Stream<RekognitionException> imagensQueORekognitionRecusa() {
    return Stream.of(
        (RekognitionException)
            erro(InvalidParameterException.builder(), 400, "InvalidParameterException"),
        (RekognitionException)
            erro(InvalidImageFormatException.builder(), 400, "InvalidImageFormatException"),
        (RekognitionException)
            erro(ImageTooLargeException.builder(), 400, "ImageTooLargeException"));
  }

  @ParameterizedTest
  @MethodSource("datasLegiveis")
  void leADataInternacionalNoFallbackQueries(String texto, List<LocalDate> esperadas) {
    textract.respondendo(FRENTE, texto, 99f);

    assertThat(conferir().datasDeNascimento()).isEqualTo(esperadas);
  }

  static Stream<Arguments> datasLegiveis() {
    return Stream.of(
        Arguments.of("25/05/1990", List.of(DATA)),
        Arguments.of(" 25/05/1990 ", List.of(DATA)),
        Arguments.of("25.05.1990", List.of(DATA)),
        Arguments.of("25-05-1990", List.of(DATA)),
        Arguments.of("1990-05-25", List.of(DATA)),
        Arguments.of("25 MAI 1990", List.of(DATA)),
        Arguments.of("10/05/1990", List.of(LocalDate.of(1990, 5, 10), LocalDate.of(1990, 10, 5))),
        Arguments.of("04/05/1990", List.of(LocalDate.of(1990, 5, 4), LocalDate.of(1990, 4, 5))),
        Arguments.of("29/02/2000", List.of(LocalDate.of(2000, 2, 29))),
        Arguments.of("10/13/1990", List.of(LocalDate.of(1990, 10, 13))),
        Arguments.of("25/12/1975", List.of(LocalDate.of(1975, 12, 25))));
  }

  @ParameterizedTest
  @ValueSource(
      strings = {
        "",
        "ilegível",
        "10/05/90",
        "31/02/1990",
        "29/02/1999",
        "13/13/1990",
        "10/05/1990 SP"
      })
  void dataForaDoFormatoNaoReconhece(String texto) {
    textract.respondendo(FRENTE, texto, 99f);

    assertThat(conferir()).isEqualTo(naoReconhecido());
  }

  @Test
  void semDataNaoReconheceNemComparaORosto(CapturedOutput saida) {
    ResultadoDoDocumento resultado = conferir();

    assertThat(resultado).isEqualTo(naoReconhecido());
    assertThat(rekognition.pedidosDeCompareFaces()).isEmpty();
    assertThat(saida).contains("não reconhecido");
  }

  @Test
  void confiancaBaixaNaoReconhece() {
    textract.respondendo(FRENTE, NASCIMENTO, ConferenciaDeDocumentoAws.CONFIANCA_MINIMA - 0.1f);

    assertThat(conferir()).isEqualTo(naoReconhecido());
    assertThat(rekognition.pedidosDeCompareFaces()).isEmpty();
  }

  @Test
  void confiancaNoLimiteReconhece() {
    textract.respondendo(FRENTE, NASCIMENTO, ConferenciaDeDocumentoAws.CONFIANCA_MINIMA);

    assertThat(conferir().dataDeNascimento()).contains(DATA);
  }

  @Test
  void usaARespostaDeMaiorConfiancaNoFallbackQueries() {
    textract.respondendo(FRENTE, "21/06/1991", 85f).respondendo(FRENTE, NASCIMENTO, 98f);

    assertThat(conferir().dataDeNascimento()).contains(DATA);
  }

  /** Data futura é a validade, não o nascimento. */
  @Test
  void dataFuturaNaoReconhece() {
    textract.respondendo(FRENTE, texto(LocalDate.now(FUSO).plusDays(1)), 99f);

    assertThat(conferir()).isEqualTo(naoReconhecido());
  }

  @Test
  void dataAnteriorA1900NaoReconhece() {
    textract.respondendo(FRENTE, "31/12/1899", 99f);

    assertThat(conferir()).isEqualTo(naoReconhecido());
  }

  @Test
  void dataEm1900Reconhece() {
    textract.respondendo(FRENTE, "01/01/1900", 99f);

    assertThat(conferir().dataDeNascimento()).contains(LocalDate.of(1900, 1, 1));
  }

  @Test
  void respostaIlegivelNaoEscondeALegivel() {
    textract.respondendo(FRENTE, "ilegível", 99f).respondendo(FRENTE, NASCIMENTO, 90f);

    assertThat(conferir().dataDeNascimento()).contains(DATA);
  }

  /** O RG antigo traz a data no verso; a foto continua na frente. */
  @Test
  void leOVersoQuandoAFrenteNaoTemData() {
    textract.respondendo(VERSO, NASCIMENTO, 99f);
    rekognition.comparando(95f);

    ResultadoDoDocumento resultado = conferir();

    assertThat(resultado.dataDeNascimento()).contains(DATA);
    assertThat(resultado.rostoConfere()).isTrue();
    assertThat(textract.pedidos())
        .extracting(p -> TextractFalso.conteudo(p.document().bytes()))
        .containsExactly(FRENTE, VERSO);
  }

  @Test
  void naoLeOVersoQuandoAFrenteTemData() {
    textract.respondendo(FRENTE, NASCIMENTO, 99f).respondendo(VERSO, "01/01/2000", 99f);

    conferir();

    assertThat(textract.pedidos()).hasSize(1);
  }

  /** Menor também passa pelo rosto: a decisão olha o rosto antes da idade. */
  @Test
  void menorDeIdadeDevolveADataEComparaORosto() {
    LocalDate menor = LocalDate.now(FUSO).minusYears(15);
    textract.respondendo(FRENTE, texto(menor), 99f);
    rekognition.comparando(99f);

    ResultadoDoDocumento resultado = conferir();

    assertThat(resultado.documentoAceito()).isTrue();
    assertThat(resultado.dataDeNascimento()).contains(menor);
    assertThat(resultado.rostoConfere()).isTrue();
  }

  /** Foto ruim no AnalyzeID não chama fallback nem compara rosto: fica não reconhecido. */
  @ParameterizedTest
  @MethodSource("documentosQueOTextractRecusa")
  void documentoQueOAnalyzeIdRecusaNaoReconheceSemFallback(
      AwsServiceException recusa, CapturedOutput saida) {
    textract.falhando(FRENTE, recusa);

    assertThat(conferir()).isEqualTo(naoReconhecido());
    assertThat(textract.pedidos()).isEmpty();
    assertThat(rekognition.pedidosDeCompareFaces()).isEmpty();
    assertThat(saida).contains("não reconhecido");
  }

  static Stream<AwsServiceException> documentosQueOTextractRecusa() {
    return Stream.of(
        erro(BadDocumentException.builder(), 400, "BadDocumentException"),
        erro(UnsupportedDocumentException.builder(), 400, "UnsupportedDocumentException"),
        erro(DocumentTooLargeException.builder(), 400, "DocumentTooLargeException"));
  }

  @ParameterizedTest
  @MethodSource("falhasDaAws")
  void falhaNoAnalyzeIdViraIndisponivel(RuntimeException falha) {
    textract.falhando(FRENTE, falha);

    FornecedorIndisponivel lancada =
        catchThrowableOfType(FornecedorIndisponivel.class, this::conferir);

    assertThat(lancada).hasMessage("AWS indisponível em analyze_id").hasNoCause();
    assertThat(rekognition.pedidosDeCompareFaces()).isEmpty();
  }

  @ParameterizedTest
  @MethodSource("falhasDaAws")
  void falhaNoAnalyzeDocumentFrenteViraIndisponivel(RuntimeException falha) {
    textract.falhandoNoAnalyzeDocument(FRENTE, falha);

    FornecedorIndisponivel lancada =
        catchThrowableOfType(FornecedorIndisponivel.class, this::conferir);

    assertThat(lancada).hasMessage("AWS indisponível em documento-frente").hasNoCause();
    assertThat(rekognition.pedidosDeCompareFaces()).isEmpty();
  }

  @ParameterizedTest
  @MethodSource("falhasDaAws")
  void falhaNoVersoViraIndisponivel(RuntimeException falha) {
    textract.falhandoNoAnalyzeDocument(VERSO, falha);

    FornecedorIndisponivel lancada =
        catchThrowableOfType(FornecedorIndisponivel.class, this::conferir);

    assertThat(lancada).hasMessage("AWS indisponível em documento-verso").hasNoCause();
  }

  @ParameterizedTest
  @MethodSource("falhasDoRekognition")
  void falhaNoRekognitionViraIndisponivel(RuntimeException falha) {
    textract.respondendo(FRENTE, NASCIMENTO, 99f);
    rekognition.falhandoNoCompareFaces(falha);

    FornecedorIndisponivel lancada =
        catchThrowableOfType(FornecedorIndisponivel.class, this::conferir);

    assertThat(lancada).hasMessage("AWS indisponível em rosto").hasNoCause();
  }

  static Stream<RuntimeException> falhasDaAws() {
    return Stream.of(
        erro(AccessDeniedException.builder(), 400, "AccessDeniedException"),
        erro(AwsServiceException.builder(), 400, "UnrecognizedClientException"),
        erro(AwsServiceException.builder(), 403, "InvalidSignatureException"),
        erro(ThrottlingException.builder(), 400, "ThrottlingException"),
        erro(
            ProvisionedThroughputExceededException.builder(),
            400,
            "ProvisionedThroughputExceededException"),
        erro(InternalServerErrorException.builder(), 500, "InternalServerError"),
        erro(AwsServiceException.builder(), 400, "InvalidParameterException"),
        ApiCallTimeoutException.create(4_000),
        SdkClientException.create("sem rede"));
  }

  static Stream<RuntimeException> falhasDoRekognition() {
    return Stream.of(
        erro(
            software.amazon.awssdk.services.rekognition.model.AccessDeniedException.builder(),
            400,
            "AccessDeniedException"),
        erro(
            software.amazon.awssdk.services.rekognition.model.ThrottlingException.builder(),
            400,
            "ThrottlingException"),
        erro(RekognitionException.builder(), 500, "InternalServerError"),
        ApiCallTimeoutException.create(4_000),
        SdkClientException.create("sem rede"));
  }

  @Test
  void acessoNegadoLogaPassoECodigo(CapturedOutput saida) {
    textract.falhando(FRENTE, erro(AccessDeniedException.builder(), 400, "AccessDeniedException"));

    catchThrowableOfType(FornecedorIndisponivel.class, this::conferir);

    assertThat(saida).contains("analyze_id").contains("AccessDeniedException");
  }

  @Test
  void logNaoTrazTextoLidoDataMrzNemImagem(CapturedOutput saida) {
    textract
        .respondendoNascimentoId(FRENTE, "04/05/1990", "1990-04-05T00:00:00", 40f)
        .respondendoMrzId(FRENTE, MRZ_TD3, 99f)
        .respondendo(FRENTE, "Fulana de Tal", 40f)
        .respondendo(VERSO, NASCIMENTO, 10f);
    conferir();
    rekognition.falhandoNoCompareFaces(
        erro(InvalidParameterException.builder(), 400, "InvalidParameterException"));
    conferir();

    assertThat(saida.getAll())
        .doesNotContain("Fulana")
        .doesNotContain(NASCIMENTO)
        .doesNotContain("04/05/1990")
        .doesNotContain("1990-04-05")
        .doesNotContain("ERIKSSON")
        .doesNotContain("900504")
        .doesNotContain("1990")
        .doesNotContain(FRENTE)
        .doesNotContain(VERSO)
        .doesNotContain(SELFIE);
  }

  @Test
  void falhaNaoCarregaMensagemDaAws() {
    textract.falhando(
        FRENTE,
        erro(AccessDeniedException.builder(), 400, "AccessDeniedException", "123456789012"));

    FornecedorIndisponivel lancada =
        catchThrowableOfType(FornecedorIndisponivel.class, this::conferir);

    assertThat(lancada.getMessage()).doesNotContain("123456789012");
  }

  @Test
  void medeAnalyzeIdNoCaminhoPrincipal() {
    textract.respondendoMrzId(FRENTE, MRZ_TD3, 99f);
    rekognition.comparando(99f);

    conferirPassaporte();

    assertThat(contagem("analyze_id", "sucesso")).isEqualTo(1);
    assertThat(contagem("documento-frente", "sucesso")).isZero();
    assertThat(contagem("documento-verso", "sucesso")).isZero();
    assertThat(contagem("rosto", "sucesso")).isEqualTo(1);
  }

  @Test
  void medeCadaChamadaNoFallback() {
    textract.respondendo(VERSO, NASCIMENTO, 99f);
    rekognition.comparando(99f);

    conferir();

    assertThat(contagem("analyze_id", "sucesso")).isEqualTo(1);
    assertThat(contagem("documento-frente", "sucesso")).isEqualTo(1);
    assertThat(contagem("documento-verso", "sucesso")).isEqualTo(1);
    assertThat(contagem("rosto", "sucesso")).isEqualTo(1);
  }

  @Test
  void medeAFalha() {
    textract.falhando(FRENTE, SdkClientException.create("sem rede"));

    catchThrowableOfType(FornecedorIndisponivel.class, this::conferir);

    assertThat(contagem("analyze_id", "falha")).isEqualTo(1);
  }

  @Test
  void fecharFechaOsDoisClientes() {
    conferencia().close();

    assertThat(textract.fechado()).isTrue();
    assertThat(rekognition.fechado()).isTrue();
  }

  @Test
  void usaRelogioInjetadoParaRejeitarDataFutura() {
    textract.respondendoNascimentoId(FRENTE, "15/12/2026", 99f);
    Clock antes = Clock.fixed(Instant.parse("2026-12-14T12:00:00Z"), FUSO);
    ConferenciaDeDocumentoAws conferidor =
        new ConferenciaDeDocumentoAws(
            textract, rekognition, new MedicaoDeFornecedor(metricas), antes);

    assertThat(
            conferidor.conferir(
                TipoDeDocumento.PASSAPORTE, imagem(FRENTE), Optional.empty(), imagem(SELFIE)))
        .isEqualTo(naoReconhecido());
  }

  @Test
  void exigeInvarianteEntreTipoDeDocumentoEVerso() {
    assertThatThrownBy(() ->
            conferencia()
                .conferir(
                    TipoDeDocumento.PASSAPORTE,
                    imagem(FRENTE),
                    Optional.of(imagem(VERSO)),
                    imagem(SELFIE)))
        .isInstanceOf(IllegalArgumentException.class);
    assertThatThrownBy(() ->
            conferencia()
                .conferir(
                    TipoDeDocumento.IDENTIDADE, imagem(FRENTE), Optional.empty(), imagem(SELFIE)))
        .isInstanceOf(IllegalArgumentException.class);
  }

  @Test
  void rejeitaMrzConflitanteEntrePaginasERecusaSufixoMalformadoNoNormalizado() {
    String outroMrz =
        "P<UTOERIKSSON<<ANNA<MARIA<<<<<<<<<<<<<<<<<<<\n"
            + "L898902C36UTO9106215F3012316<<<<<<<<<<<<<<<4";
    textract
        .respondendoMrzId(FRENTE, MRZ_TD3, 95f)
        .respondendoMrzId(VERSO, outroMrz, 95f)
        .respondendoNascimentoId(VERSO, "ilegivel", "1990-05-25Tnao-data", 95f);

    assertThat(conferir()).isEqualTo(naoReconhecido());
  }

  private ResultadoDoDocumento conferir() {
    return conferencia()
        .conferir(
            TipoDeDocumento.IDENTIDADE, imagem(FRENTE), Optional.of(imagem(VERSO)), imagem(SELFIE));
  }

  private ResultadoDoDocumento conferirPassaporte() {
    return conferencia()
        .conferir(TipoDeDocumento.PASSAPORTE, imagem(FRENTE), Optional.empty(), imagem(SELFIE));
  }

  private ConferenciaDeDocumentoAws conferencia() {
    return new ConferenciaDeDocumentoAws(textract, rekognition, new MedicaoDeFornecedor(metricas));
  }

  private long contagem(String operacao, String desfecho) {
    @Nullable Timer timer =
        metricas
            .find("duora.verificacao.fornecedor")
            .tags("fornecedor", "aws", "operacao", operacao, "desfecho", desfecho)
            .timer();
    return timer == null ? 0 : timer.count();
  }

  private static String texto(LocalDate data) {
    return "%02d/%02d/%d".formatted(data.getDayOfMonth(), data.getMonthValue(), data.getYear());
  }

  private static ResultadoDoDocumento naoReconhecido() {
    return new ResultadoDoDocumento(false, List.of(), false);
  }

  /** Os falsos respondem pelo texto que vem depois do mágico JPEG. */
  private static Imagem imagem(String conteudo) {
    return Imagem.ler(TextractFalso.jpeg(conteudo)).orElseThrow();
  }

  private static AwsServiceException erro(
      AwsServiceException.Builder builder, int status, String codigo) {
    return erro(builder, status, codigo, "mensagem da AWS");
  }

  private static AwsServiceException erro(
      AwsServiceException.Builder builder, int status, String codigo, String mensagem) {
    return builder
        .statusCode(status)
        .message(mensagem)
        .awsErrorDetails(AwsErrorDetails.builder().errorCode(codigo).errorMessage(mensagem).build())
        .build();
  }

  /** Permite simular falha por imagem de origem (ex.: frente sem rosto e verso com rosto). */
  private static final class RekognitionPorOrigem implements RekognitionClient {

    private final RekognitionFalso delegado;
    private final Map<String, RuntimeException> falhasPorOrigem = new HashMap<>();

    private RekognitionPorOrigem(RekognitionFalso delegado) {
      this.delegado = delegado;
    }

    RekognitionPorOrigem falhandoNaOrigem(String origem, RuntimeException falha) {
      falhasPorOrigem.put(origem, falha);
      return this;
    }

    @Override
    public CompareFacesResponse compareFaces(CompareFacesRequest pedido) {
      String origem = TextractFalso.conteudo(pedido.sourceImage().bytes());
      delegado.falhandoNoCompareFaces(falhasPorOrigem.get(origem));
      return delegado.compareFaces(pedido);
    }

    @Override
    public String serviceName() {
      return delegado.serviceName();
    }

    @Override
    public void close() {
      delegado.close();
    }
  }
}
