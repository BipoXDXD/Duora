package bipotheking.net.duora.csam.infra;

import bipotheking.net.duora.csam.VerificacaoDeCsam;
import java.nio.file.Path;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/** Implementação nula usada quando {@code duora.imagens.csam.provedor=nenhum} (ou ausente). */
@Component
@ConditionalOnProperty(
    name = "duora.imagens.csam.provedor",
    havingValue = "nenhum",
    matchIfMissing = true)
class SemVerificacaoDeCsam implements VerificacaoDeCsam {

  @Override
  public Resultado avaliar(Path jpeg) {
    return new Resultado.Limpa();
  }
}
