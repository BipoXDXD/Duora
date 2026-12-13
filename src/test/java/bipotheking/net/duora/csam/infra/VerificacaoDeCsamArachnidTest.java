package bipotheking.net.duora.csam.infra;

import static org.assertj.core.api.Assertions.assertThat;

import bipotheking.net.duora.csam.ConfiguracaoCsam;
import bipotheking.net.duora.csam.ConfiguracaoCsam.Provedor;
import bipotheking.net.duora.csam.VerificacaoDeCsam.Resultado;
import bipotheking.net.duora.web.ServidorHttpLento;
import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import javax.imageio.ImageIO;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.slf4j.LoggerFactory;
import org.springframework.web.client.RestClient;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/** Testes HTTP locais do {@link VerificacaoDeCsamArachnid} usando {@link HttpServer}. */
class VerificacaoDeCsamArachnidTest {

  private static final JsonMapper JSON = JsonMapper.builder().build();
  private static final String USUARIO = "duora-usuario";
  private static final String SENHA = "segredo-arachnid-super-confidencial";

  @TempDir private Path temporarios;

  private HttpServer servidor;
  private Path jpegValido;
  private SimpleMeterRegistry metricas;
  private final AtomicInteger chamadas = new AtomicInteger();
  private final AtomicReference<String> metodoRecebido = new AtomicReference<>();
  private final AtomicReference<String> caminhoRecebido = new AtomicReference<>();
  private final AtomicReference<String> autorizacaoRecebida = new AtomicReference<>();
  private final AtomicReference<String> contentTypeRecebido = new AtomicReference<>();
  private final AtomicReference<String> corpoRecebido = new AtomicReference<>();
  private volatile int statusResposta = 200;
  private volatile String jsonResposta = "{}";
  private volatile boolean responderAutoLimpa = false;
  private volatile boolean omitirPrimeiroHash = false;
  private volatile String classificacaoDoPrimeiroHash = "no-known-match";

  @BeforeEach
  void preparar() throws IOException {
    metricas = new SimpleMeterRegistry();
    jpegValido = temporarios.resolve("foto.jpg");
    ImageIO.write(imagemTeste(), "jpg", jpegValido.toFile());

    servidor = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
    servidor.createContext("/v1/pdq", this::tratarRequisicao);
    servidor.start();
  }

  @AfterEach
  void encerrar() {
    if (servidor != null) {
      servidor.stop(0);
    }
  }

  @Test
  void enviaBasicAuthEPayloadBase64ERetornaLimpaQuandoTodosSemCorrespondencia() {
    responderAutoLimpa = true;
    VerificacaoDeCsamArachnid cliente = cliente(false, Duration.ofSeconds(2));

    Resultado resultado = cliente.avaliar(jpegValido);

    assertThat(resultado).isEqualTo(new Resultado.Limpa());
    assertThat(chamadas.get()).isEqualTo(1);
    assertThat(metodoRecebido.get()).isEqualTo("POST");
    assertThat(caminhoRecebido.get()).isEqualTo("/v1/pdq");
    assertThat(contentTypeRecebido.get()).contains("application/json");
    String esperadoAuth =
        "Basic "
            + Base64.getEncoder()
                .encodeToString((USUARIO + ":" + SENHA).getBytes(StandardCharsets.UTF_8));
    assertThat(autorizacaoRecebida.get()).isEqualTo(esperadoAuth);

    JsonNode json = JSON.readTree(corpoRecebido.get());
    assertThat(json.get("hashes").isArray()).isTrue();
    assertThat(json.get("hashes").size()).isBetween(1, 8);
    for (JsonNode item : json.get("hashes")) {
      String h = item.asString();
      assertThat(h).hasSize(44);
      assertThat(Base64.getDecoder().decode(h)).hasSize(32);
    }
    assertThat(contador("limpa")).isEqualTo(1.0);
  }

  @Test
  void retornaCorrespondenciaParaCsam() {
    responderAutoLimpa = true;
    classificacaoDoPrimeiroHash = "csam";
    VerificacaoDeCsamArachnid cliente = cliente(false, Duration.ofSeconds(2));

    Resultado resultado = cliente.avaliar(jpegValido);

    assertThat(resultado).isEqualTo(new Resultado.Correspondencia("csam"));
    assertThat(contador("correspondencia")).isEqualTo(1.0);
  }

  @Test
  void retornaCorrespondenciaParaHarmfulAbusiveMaterial() {
    responderAutoLimpa = true;
    classificacaoDoPrimeiroHash = "harmful-abusive-material";
    VerificacaoDeCsamArachnid cliente = cliente(false, Duration.ofSeconds(2));

    Resultado resultado = cliente.avaliar(jpegValido);

    assertThat(resultado).isEqualTo(new Resultado.Correspondencia("harmful-abusive-material"));
    assertThat(contador("correspondencia")).isEqualTo(1.0);
  }

  @Test
  void classificacaoTestDependeDaFlagAceitarClassificacaoTeste() {
    responderAutoLimpa = true;
    classificacaoDoPrimeiroHash = "test";

    Resultado comFlagDesligada = cliente(false, Duration.ofSeconds(2)).avaliar(jpegValido);
    assertThat(comFlagDesligada).isEqualTo(new Resultado.Indisponivel());
    assertThat(contador("indisponivel")).isEqualTo(1.0);

    Resultado comFlagLigada = cliente(true, Duration.ofSeconds(2)).avaliar(jpegValido);
    assertThat(comFlagLigada).isEqualTo(new Resultado.Correspondencia("test"));
    assertThat(contador("correspondencia")).isEqualTo(1.0);
  }

  @Test
  void respostaParcialSemUmDosHashesRetornaIndisponivel() {
    responderAutoLimpa = true;
    omitirPrimeiroHash = true;
    VerificacaoDeCsamArachnid cliente = cliente(false, Duration.ofSeconds(2));

    Resultado resultado = cliente.avaliar(jpegValido);

    assertThat(resultado).isEqualTo(new Resultado.Indisponivel());
    assertThat(contador("indisponivel")).isEqualTo(1.0);
  }

  @Test
  void classificacaoDesconhecidaRetornaIndisponivel() {
    responderAutoLimpa = true;
    classificacaoDoPrimeiroHash = "categoria-inesperada";
    VerificacaoDeCsamArachnid cliente = cliente(false, Duration.ofSeconds(2));

    Resultado resultado = cliente.avaliar(jpegValido);

    assertThat(resultado).isEqualTo(new Resultado.Indisponivel());
    assertThat(contador("indisponivel")).isEqualTo(1.0);
  }

  @ParameterizedTest
  @ValueSource(ints = {401, 429, 500})
  void errosHttpRetornamIndisponivel(int status) {
    statusResposta = status;
    jsonResposta = "{\"error\":\"falha\"}";
    VerificacaoDeCsamArachnid cliente = cliente(false, Duration.ofSeconds(2));

    Resultado resultado = cliente.avaliar(jpegValido);

    assertThat(resultado).isEqualTo(new Resultado.Indisponivel());
    assertThat(contador("indisponivel")).isEqualTo(1.0);
  }

  @Test
  void redirecionamentoHttpNaoESeguidoERetornaIndisponivel() {
    responderAutoLimpa = false;
    statusResposta = 302;
    jsonResposta = "";
    VerificacaoDeCsamArachnid cliente = cliente(false, Duration.ofSeconds(2));

    Resultado resultado = cliente.avaliar(jpegValido);

    assertThat(resultado).isEqualTo(new Resultado.Indisponivel());
    assertThat(chamadas.get()).isEqualTo(1);
    assertThat(contador("indisponivel")).isEqualTo(1.0);
  }

  @Test
  void jsonInvalidoRetornaIndisponivel() {
    statusResposta = 200;
    jsonResposta = "{json-quebrado";
    VerificacaoDeCsamArachnid cliente = cliente(false, Duration.ofSeconds(2));

    Resultado resultado = cliente.avaliar(jpegValido);

    assertThat(resultado).isEqualTo(new Resultado.Indisponivel());
    assertThat(contador("indisponivel")).isEqualTo(1.0);
  }

  @Test
  void timeoutDeLeituraRetornaIndisponivel() {
    try (ServidorHttpLento lento = ServidorHttpLento.iniciar(Duration.ofSeconds(2))) {
      ConfiguracaoCsam config =
          new ConfiguracaoCsam(
              Provedor.ARACHNID,
              lento.uri().toString(),
              USUARIO,
              SENHA,
              Duration.ofSeconds(1),
              Duration.ofMillis(200),
              false);
      VerificacaoDeCsamArachnid cliente =
          VerificacaoDeCsamArachnid.comTimeouts(RestClient.builder(), config, metricas);

      long inicio = System.nanoTime();
      Resultado resultado = cliente.avaliar(jpegValido);
      Duration decorrido = Duration.ofNanos(System.nanoTime() - inicio);

      assertThat(resultado).isEqualTo(new Resultado.Indisponivel());
      assertThat(decorrido).isLessThan(Duration.ofSeconds(1));
      assertThat(contador("indisponivel")).isEqualTo(1.0);
    }
  }

  @Test
  void imagemCorrompidaRetornaIndisponivelSemChamarServidor() throws IOException {
    Path corrompida = temporarios.resolve("corrompida.jpg");
    Files.writeString(corrompida, "lixo");
    VerificacaoDeCsamArachnid cliente = cliente(false, Duration.ofSeconds(2));

    Resultado resultado = cliente.avaliar(corrompida);

    assertThat(resultado).isEqualTo(new Resultado.Indisponivel());
    assertThat(chamadas.get()).isZero();
    assertThat(contador("indisponivel")).isEqualTo(1.0);
  }

  @Test
  void nuncaLogaSenhaAutorizacaoOuHashes() throws IOException {
    Logger logger = (Logger) LoggerFactory.getLogger(VerificacaoDeCsamArachnid.class);
    ListAppender<ILoggingEvent> appender = new ListAppender<>();
    appender.start();
    logger.addAppender(appender);
    try {
      List<String> hashesDaImagem = new HashPdq().gerarHashes(jpegValido);
      statusResposta = 401;
      jsonResposta = "{\"detail\":\"unauthorized\"}";
      cliente(false, Duration.ofSeconds(2)).avaliar(jpegValido);

      responderAutoLimpa = true;
      statusResposta = 200;
      classificacaoDoPrimeiroHash = "csam";
      cliente(false, Duration.ofSeconds(2)).avaliar(jpegValido);

      String tudoLogado =
          appender.list.stream()
              .map(ILoggingEvent::getFormattedMessage)
              .reduce("", (a, b) -> a + "\n" + b);
      assertThat(tudoLogado).doesNotContain(SENHA);
      assertThat(tudoLogado).doesNotContain(USUARIO);
      assertThat(tudoLogado).doesNotContain("Basic ");
      for (String hash : hashesDaImagem) {
        assertThat(tudoLogado).doesNotContain(hash);
      }
    } finally {
      logger.detachAppender(appender);
    }
  }

  private VerificacaoDeCsamArachnid cliente(boolean aceitarTeste, Duration leitura) {
    String urlBase = "http://127.0.0.1:" + servidor.getAddress().getPort();
    ConfiguracaoCsam config =
        new ConfiguracaoCsam(
            Provedor.ARACHNID,
            urlBase,
            USUARIO,
            SENHA,
            Duration.ofSeconds(1),
            leitura,
            aceitarTeste);
    return VerificacaoDeCsamArachnid.comTimeouts(RestClient.builder(), config, metricas);
  }

  private double contador(String resultado) {
    var counter = metricas.find("duora.imagens.csam").tag("resultado", resultado).counter();
    return counter == null ? 0.0 : counter.count();
  }

  private void tratarRequisicao(HttpExchange troca) throws IOException {
    try (troca) {
      chamadas.incrementAndGet();
      metodoRecebido.set(troca.getRequestMethod());
      caminhoRecebido.set(troca.getRequestURI().getPath());
      autorizacaoRecebida.set(troca.getRequestHeaders().getFirst("Authorization"));
      contentTypeRecebido.set(troca.getRequestHeaders().getFirst("Content-Type"));
      String corpo = new String(troca.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
      corpoRecebido.set(corpo);

      byte[] respostaBytes;
      if (responderAutoLimpa) {
        JsonNode requisicao = JSON.readTree(corpo);
        List<String> hashes = new ArrayList<>();
        for (JsonNode n : requisicao.get("hashes")) {
          hashes.add(n.asString());
        }
        Map<String, Object> escaneados = new LinkedHashMap<>();
        for (int i = 0; i < hashes.size(); i++) {
          if (omitirPrimeiroHash && i == 0) {
            continue;
          }
          String classificacao = i == 0 ? classificacaoDoPrimeiroHash : "no-known-match";
          Map<String, Object> detalhe = new LinkedHashMap<>();
          detalhe.put("classification", classificacao);
          detalhe.put("match_type", "no-known-match".equals(classificacao) ? null : "exact");
          detalhe.put("near_match_details", Map.of("extra_field", 1));
          escaneados.put(hashes.get(i), detalhe);
        }
        respostaBytes =
            JSON.writeValueAsString(Map.of("scanned_hashes", escaneados))
                .getBytes(StandardCharsets.UTF_8);
      } else {
        respostaBytes = jsonResposta.getBytes(StandardCharsets.UTF_8);
      }

      troca.getResponseHeaders().add("Content-Type", "application/json");
      if (statusResposta == 302) {
        troca.getResponseHeaders().add("Location", "/outro-destino");
      }
      troca.sendResponseHeaders(statusResposta, respostaBytes.length);
      troca.getResponseBody().write(respostaBytes);
    }
  }

  private static BufferedImage imagemTeste() {
    BufferedImage img = new BufferedImage(128, 128, BufferedImage.TYPE_INT_RGB);
    for (int y = 0; y < 128; y++) {
      for (int x = 0; x < 128; x++) {
        int r = (x * 2 + y) % 256;
        int g = (y * 2) % 256;
        int b = (x + y * 3) % 256;
        img.setRGB(x, y, (r << 16) | (g << 8) | b);
      }
    }
    return img;
  }
}
