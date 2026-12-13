package bipotheking.net.duora.chat;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import bipotheking.net.duora.conta.ContasDeTeste;
import bipotheking.net.duora.conta.ContasDeTeste.ContaDeTeste;
import bipotheking.net.duora.csam.RespostaACsam;
import bipotheking.net.duora.csam.VerificacaoDeCsam;
import bipotheking.net.duora.csam.VerificacaoDeCsam.Resultado;
import bipotheking.net.duora.eventos.EntregaEspia;
import bipotheking.net.duora.perfil.FotosDeTeste;
import bipotheking.net.duora.sala.EncontrosDeTeste;
import bipotheking.net.duora.web.BancoDeTeste;
import bipotheking.net.duora.web.ConfigDeImagens;
import bipotheking.net.duora.web.MesmaOrigem;
import bipotheking.net.duora.web.ModeracaoDeImagem;
import bipotheking.net.duora.web.ModeracaoDeImagem.Veredito;
import jakarta.servlet.http.Cookie;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.ResultActions;

/**
 * Testes HTTP de {@code POST /api/encontro/imagens} para moderação indisponível (fail-closed) e
 * verificação CSAM, validando status HTTP, tradução estrita em inglês ({@code
 * duora.idioma.estrito}) e ausência de efeitos colaterais.
 */
@Import(EncontrosDeTeste.class)
class ImagensDoEncontroCsamApiTest extends BancoDeTeste {

  private static final LocalDate NASCIMENTO = LocalDate.of(1995, 3, 1);
  private static final byte[] RETRATO = FotosDeTeste.fixture(FotosDeTeste.RETRATO);

  @MockitoBean private VerificacaoDeCsam verificacaoDeCsam;
  @MockitoBean private ModeracaoDeImagem moderacao;
  @MockitoBean private RespostaACsam respostaACsam;

  @Autowired private ContasDeTeste contas;
  @Autowired private EncontrosDeTeste pares;
  @Autowired private EntregaEspia espia;
  @Autowired private ConfigDeImagens configDeImagens;

  @BeforeEach
  void configurarDubles() {
    espia.esquecer();
    when(verificacaoDeCsam.avaliar(any())).thenReturn(new Resultado.Limpa());
  }

  @Test
  void moderacaoIndisponivelResponde503EmPortuguesEIngles() throws Exception {
    ContaDeTeste ana = contas.criar("Ana", NASCIMENTO);
    ContaDeTeste bia = contas.criar("Bia", NASCIMENTO);
    String encontroId = entrarNoEncontro(ana, bia);
    long antesDisco = contarArquivosEncontro();
    when(moderacao.configurada()).thenReturn(true);
    when(moderacao.avaliar(any())).thenReturn(Veredito.INDISPONIVEL);

    enviarImagem(ana)
        .andExpect(status().isServiceUnavailable())
        .andExpect(jsonPath("$.codigo").value("PROCESSAMENTO_INDISPONIVEL"))
        .andExpect(
            jsonPath("$.mensagem")
                .value(
                    "Não conseguimos processar a imagem agora. Tente de novo em alguns minutos."));

    mvc.perform(
            multipart("/api/encontro/imagens")
                .file(retratoFile())
                .header(MesmaOrigem.CABECALHO, "1")
                .cookie(cookie(ana), new Cookie("idioma", "en")))
        .andExpect(status().isServiceUnavailable())
        .andExpect(jsonPath("$.codigo").value("PROCESSAMENTO_INDISPONIVEL"))
        .andExpect(jsonPath("$.title").value("Processing unavailable"))
        .andExpect(
            jsonPath("$.mensagem")
                .value("We couldn't process the image right now. Try again in a few minutes."));

    assertThat(contarImagensNoBanco(encontroId)).isZero();
    assertThat(contarArquivosEncontro()).isEqualTo(antesDisco);
    verifyNoInteractions(respostaACsam);
  }

  @Test
  void csamIndisponivelResponde503SemChamarRekognition() throws Exception {
    ContaDeTeste ana = contas.criar("Ana", NASCIMENTO);
    ContaDeTeste bia = contas.criar("Bia", NASCIMENTO);
    String encontroId = entrarNoEncontro(ana, bia);
    long antesDisco = contarArquivosEncontro();
    when(verificacaoDeCsam.avaliar(any())).thenReturn(new Resultado.Indisponivel());

    mvc.perform(
            multipart("/api/encontro/imagens")
                .file(retratoFile())
                .header(MesmaOrigem.CABECALHO, "1")
                .header(HttpHeaders.ACCEPT_LANGUAGE, "en")
                .cookie(cookie(ana)))
        .andExpect(status().isServiceUnavailable())
        .andExpect(jsonPath("$.codigo").value("PROCESSAMENTO_INDISPONIVEL"))
        .andExpect(
            jsonPath("$.mensagem")
                .value("We couldn't process the image right now. Try again in a few minutes."));

    verifyNoInteractions(moderacao);
    verifyNoInteractions(respostaACsam);
    assertThat(contarImagensNoBanco(encontroId)).isZero();
    assertThat(contarArquivosEncontro()).isEqualTo(antesDisco);
  }

  @Test
  void csamCorrespondenciaResponde403RegistraAbusoENaoGravaNemNotifica() throws Exception {
    ContaDeTeste ana = contas.criar("Ana", NASCIMENTO);
    ContaDeTeste bia = contas.criar("Bia", NASCIMENTO);
    String encontroId = entrarNoEncontro(ana, bia);
    long antesDisco = contarArquivosEncontro();
    espia.esquecer();
    espia.conectar(ana.id());
    espia.conectar(bia.id());
    when(verificacaoDeCsam.avaliar(any())).thenReturn(new Resultado.Correspondencia("csam"));

    String corpo =
        enviarImagem(ana)
            .andExpect(status().isForbidden())
            .andExpect(jsonPath("$.codigo").value("CONTA_INDISPONIVEL"))
            .andExpect(jsonPath("$.situacao").value("SUSPENSA"))
            .andExpect(jsonPath("$.mensagem").value("Esta conta não está disponível."))
            .andReturn()
            .getResponse()
            .getContentAsString();
    assertThat(corpo).doesNotContainIgnoringCase("csam");

    verify(respostaACsam).registrar(eq(ana.id().valor()), any(), eq("csam"));
    verifyNoInteractions(moderacao);
    assertThat(contarImagensNoBanco(encontroId)).isZero();
    assertThat(contarArquivosEncontro()).isEqualTo(antesDisco);
    assertThat(eventosChatDe(bia.id().valor())).isZero();
  }

  private String entrarNoEncontro(ContaDeTeste ana, ContaDeTeste bia) throws Exception {
    String id = pares.parear(ana, bia);
    mvc.perform(get("/api/encontro").cookie(cookie(ana))).andExpect(status().isOk());
    mvc.perform(get("/api/encontro").cookie(cookie(bia))).andExpect(status().isOk());
    consentir(ana);
    consentir(bia);
    return id;
  }

  private void consentir(ContaDeTeste conta) throws Exception {
    mvc.perform(
            post("/api/encontro/imagens/consentimento")
                .header(MesmaOrigem.CABECALHO, "1")
                .cookie(cookie(conta))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"aceito\":true}"))
        .andExpect(status().isOk());
  }

  private ResultActions enviarImagem(ContaDeTeste conta) throws Exception {
    return mvc.perform(
        multipart("/api/encontro/imagens")
            .file(retratoFile())
            .header(MesmaOrigem.CABECALHO, "1")
            .cookie(cookie(conta)));
  }

  private static MockMultipartFile retratoFile() {
    return new MockMultipartFile("imagem", "retrato.jpg", "image/jpeg", RETRATO);
  }

  private long contarImagensNoBanco(String encontroId) {
    return jdbc.sql("select count(*) from imagem_encontro where encontro_id = :id")
        .param("id", UUID.fromString(encontroId))
        .query(Long.class)
        .single();
  }

  private long contarArquivosEncontro() throws Exception {
    Path pasta = configDeImagens.dir().resolve("encontro");
    if (!Files.isDirectory(pasta)) {
      return 0;
    }
    try (var arquivos = Files.walk(pasta)) {
      return arquivos.filter(Files::isRegularFile).count();
    }
  }

  private long eventosChatDe(UUID contaId) {
    return jdbc.sql(
            "select count(*) from evento_conta where conta_id = :conta and nome = 'chat.encontro.mensagem'")
        .param("conta", contaId)
        .query(Long.class)
        .single();
  }

  private static Cookie cookie(ContaDeTeste conta) {
    String[] partes = conta.cookie().split("=", 2);
    return new Cookie(partes[0], partes[1]);
  }
}
