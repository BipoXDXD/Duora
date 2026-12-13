package bipotheking.net.duora.csam.infra;

import bipotheking.net.duora.csam.ConfiguracaoCsam;
import bipotheking.net.duora.csam.VerificacaoDeCsam;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.Meter.MeterProvider;
import io.micrometer.core.instrument.MeterRegistry;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.http.client.ClientHttpRequestFactoryBuilder;
import org.springframework.boot.http.client.HttpClientSettings;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;

/**
 * Cliente REST do Arachnid Shield ({@code POST /v1/pdq}). Envia apenas hashes PDQ em Base64 (a
 * imagem nunca sai do servidor) e falha fechado ({@link Resultado.Indisponivel}) em qualquer erro,
 * timeout, resposta parcial ou classificação desconhecida. Nunca registra senha, cabeçalho {@code
 * Authorization} ou hashes no log.
 */
final class VerificacaoDeCsamArachnid implements VerificacaoDeCsam {

  private static final Logger LOG = LoggerFactory.getLogger(VerificacaoDeCsamArachnid.class);

  private static final String CLASSIFICACAO_LIMPA = "no-known-match";
  private static final Set<String> CLASSIFICACOES_BLOQUEADAS =
      Set.of("csam", "harmful-abusive-material");

  private final RestClient cliente;
  private final URI endpoint;
  private final String usuario;
  private final String senha;
  private final boolean aceitarClassificacaoTeste;
  private final HashPdq hashPdq;
  private final MeterProvider<Counter> contadores;

  VerificacaoDeCsamArachnid(
      RestClient.Builder builder,
      ConfiguracaoCsam config,
      HashPdq hashPdq,
      MeterRegistry metricas) {
    this.cliente = builder.build();
    this.endpoint = endpointPdq(config.urlBase());
    this.usuario = Objects.requireNonNull(config.usuario(), "duora.imagens.csam.usuario");
    this.senha = Objects.requireNonNull(config.senha(), "duora.imagens.csam.senha");
    this.aceitarClassificacaoTeste = config.aceitarClassificacaoTeste();
    this.hashPdq = hashPdq;
    this.contadores =
        Counter.builder("duora.imagens.csam")
            .description("Resultados da verificação perceptual de CSAM")
            .withRegistry(metricas);
  }

  /** Instância de produção com timeouts de conexão e leitura vindos de {@link ConfiguracaoCsam}. */
  static VerificacaoDeCsamArachnid comTimeouts(
      RestClient.Builder builder, ConfiguracaoCsam config, MeterRegistry metricas) {
    HttpClientSettings timeouts =
        HttpClientSettings.defaults()
            .withConnectTimeout(config.timeoutConexao())
            .withReadTimeout(config.timeoutLeitura());
    return new VerificacaoDeCsamArachnid(
        builder.requestFactory(
            ClientHttpRequestFactoryBuilder.jdk()
                .withHttpClientCustomizer(http -> http.followRedirects(HttpClient.Redirect.NEVER))
                .build(timeouts)),
        config,
        new HashPdq(),
        metricas);
  }

  @Override
  public Resultado avaliar(Path jpeg) {
    List<String> hashes;
    try {
      hashes = hashPdq.gerarHashes(jpeg);
    } catch (IOException | RuntimeException e) {
      LOG.warn(
          "Falha ao calcular hash PDQ ({}): verificação indisponível",
          e.getClass().getSimpleName());
      return indisponivel();
    }
    if (hashes.isEmpty()) {
      return indisponivel();
    }

    ResponseEntity<RespostaPdq> resposta;
    try {
      resposta =
          cliente
              .post()
              .uri(endpoint)
              .headers(
                  cabecalhos -> cabecalhos.setBasicAuth(usuario, senha, StandardCharsets.UTF_8))
              .contentType(MediaType.APPLICATION_JSON)
              .accept(MediaType.APPLICATION_JSON)
              .body(new PedidoPdq(hashes))
              .retrieve()
              .toEntity(RespostaPdq.class);
    } catch (RestClientResponseException e) {
      LOG.warn(
          "Arachnid Shield respondeu {}: verificação CSAM indisponível", e.getStatusCode().value());
      return indisponivel();
    } catch (RestClientException e) {
      LOG.warn(
          "Arachnid Shield indisponível ({})", e.getMostSpecificCause().getClass().getSimpleName());
      return indisponivel();
    }

    RespostaPdq corpo = resposta.getBody();
    if (resposta.getStatusCode().value() != 200 || corpo == null || corpo.scannedHashes() == null) {
      LOG.warn("Arachnid Shield devolveu resposta inválida");
      return indisponivel();
    }

    return decidir(hashes, corpo.scannedHashes());
  }

  private Resultado decidir(List<String> hashes, Map<String, @Nullable HashEscaneado> escaneados) {
    for (String hash : hashes) {
      HashEscaneado item = escaneados.get(hash);
      if (item != null && ehCorrespondencia(item.classification())) {
        String classificacao = Objects.requireNonNull(item.classification());
        contadores.withTags("resultado", "correspondencia").increment();
        return new Resultado.Correspondencia(classificacao);
      }
    }
    for (String hash : hashes) {
      HashEscaneado item = escaneados.get(hash);
      if (item == null || !CLASSIFICACAO_LIMPA.equals(item.classification())) {
        LOG.warn("Arachnid Shield devolveu resposta parcial ou classificação desconhecida");
        return indisponivel();
      }
    }
    contadores.withTags("resultado", "limpa").increment();
    return new Resultado.Limpa();
  }

  private boolean ehCorrespondencia(@Nullable String classificacao) {
    if (classificacao == null) {
      return false;
    }
    return CLASSIFICACOES_BLOQUEADAS.contains(classificacao)
        || (aceitarClassificacaoTeste && "test".equals(classificacao));
  }

  private Resultado indisponivel() {
    contadores.withTags("resultado", "indisponivel").increment();
    return new Resultado.Indisponivel();
  }

  private static URI endpointPdq(String urlBase) {
    String base = urlBase.trim();
    while (base.endsWith("/")) {
      base = base.substring(0, base.length() - 1);
    }
    return URI.create(base + "/v1/pdq");
  }

  record PedidoPdq(List<String> hashes) {}

  @JsonIgnoreProperties(ignoreUnknown = true)
  record RespostaPdq(
      @JsonProperty("scanned_hashes")
          @Nullable Map<String, @Nullable HashEscaneado> scannedHashes) {}

  @JsonIgnoreProperties(ignoreUnknown = true)
  record HashEscaneado(
      @Nullable String classification,
      @JsonProperty("match_type") @Nullable String matchType,
      @JsonProperty("near_match_details") @Nullable Object nearMatchDetails) {}
}
