package bipotheking.net.duora.csam.infra;

import bipotheking.net.duora.csam.VerificacaoDeCsam;
import java.nio.file.Path;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.core.env.Environment;
import org.springframework.stereotype.Component;

/** Implementação nula usada quando {@code duora.imagens.csam.provedor=nenhum} (ou ausente). */
@Component
@ConditionalOnProperty(
    name = "duora.imagens.csam.provedor",
    havingValue = "nenhum",
    matchIfMissing = true)
class SemVerificacaoDeCsam implements VerificacaoDeCsam {

  private static final Logger LOG = LoggerFactory.getLogger(SemVerificacaoDeCsam.class);

  SemVerificacaoDeCsam() {}

  @Autowired
  SemVerificacaoDeCsam(Environment environment) {
    if (environment.matchesProfiles("prod")) {
      if (Boolean.TRUE.equals(
          environment.getProperty("duora.cadastro.aberto", Boolean.class, false))) {
        throw new IllegalStateException(
            "Verificação automática de CSAM (duora.imagens.csam.provedor) não pode estar"
                + " desligada em produção com cadastro aberto; monte as credenciais em"
                + " /run/segredos/");
      }
      LOG.warn(
          "Verificação automática de CSAM está DESLIGADA em produção (duora.imagens.csam.provedor=nenhum); monte as credenciais em /run/segredos/ para ativá-la");
    }
  }

  @Override
  public Resultado avaliar(Path jpeg) {
    return new Resultado.Limpa();
  }
}
