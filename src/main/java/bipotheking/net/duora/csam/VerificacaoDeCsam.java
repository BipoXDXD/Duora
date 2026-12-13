package bipotheking.net.duora.csam;

import java.nio.file.Path;
import java.util.Objects;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Verificação perceptual (hash PDQ) contra base conhecida de CSAM antes da moderação visual e do
 * armazenamento público. A imagem não sai do servidor.
 */
public interface VerificacaoDeCsam {

  Logger LOG = LoggerFactory.getLogger(VerificacaoDeCsam.class);

  Resultado avaliar(Path jpeg);

  /**
   * Avalia em modo fail-closed: qualquer exceção não tratada vira {@link Resultado.Indisponivel}.
   */
  static Resultado avaliarSeguro(VerificacaoDeCsam verificacao, Path jpeg) {
    Objects.requireNonNull(verificacao, "verificacao");
    Objects.requireNonNull(jpeg, "jpeg");
    try {
      return Objects.requireNonNull(verificacao.avaliar(jpeg));
    } catch (RuntimeException erro) {
      LOG.warn(
          "A verificação CSAM falhou ({}): envio bloqueado em modo seguro",
          erro.getClass().getSimpleName());
      return new Resultado.Indisponivel();
    }
  }

  /** Desfecho fechado da verificação CSAM: apenas {@link Limpa} autoriza prosseguir. */
  sealed interface Resultado {

    record Limpa() implements Resultado {}

    record Correspondencia(String classificacao) implements Resultado {}

    record Indisponivel() implements Resultado {}
  }
}
