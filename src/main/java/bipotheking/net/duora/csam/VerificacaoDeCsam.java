package bipotheking.net.duora.csam;

import java.nio.file.Path;

/**
 * Verificação perceptual (hash PDQ) contra base conhecida de CSAM antes da moderação visual e do
 * armazenamento público. A imagem não sai do servidor.
 */
public interface VerificacaoDeCsam {

  Resultado avaliar(Path jpeg);

  /** Desfecho fechado da verificação CSAM: apenas {@link Limpa} autoriza prosseguir. */
  sealed interface Resultado {

    record Limpa() implements Resultado {}

    record Correspondencia(String classificacao) implements Resultado {}

    record Indisponivel() implements Resultado {}
  }
}
