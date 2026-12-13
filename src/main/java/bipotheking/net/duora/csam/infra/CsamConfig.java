package bipotheking.net.duora.csam.infra;

import bipotheking.net.duora.csam.ConfiguracaoCsam;
import io.micrometer.core.instrument.MeterRegistry;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.client.RestClient;

/**
 * Registra o cliente real do Arachnid Shield quando {@code duora.imagens.csam.provedor=arachnid}.
 * Quando {@code nenhum} (ou ausente), {@link SemVerificacaoDeCsam} assume.
 */
@Configuration(proxyBeanMethods = false)
class CsamConfig {

  @Bean
  @ConditionalOnProperty(name = "duora.imagens.csam.provedor", havingValue = "arachnid")
  VerificacaoDeCsamArachnid verificacaoDeCsamArachnid(
      ObjectProvider<RestClient.Builder> builder, ConfiguracaoCsam config, MeterRegistry metricas) {
    GuardaCsam.validar(config);
    return VerificacaoDeCsamArachnid.comTimeouts(
        builder.getIfAvailable(RestClient::builder), config, metricas);
  }
}
