package bipotheking.net.duora.moderacao;

import bipotheking.net.duora.conta.ContaId;
import bipotheking.net.duora.csam.RespostaACsam;
import bipotheking.net.duora.web.ImagemProcessada;
import java.util.Objects;
import java.util.UUID;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Component;

/**
 * Conecta a detecção automática de hash CSAM à abertura imediata de caso isolado e suspensão da
 * conta suspeita em {@link CasosDeAbusoInfantil}.
 */
@Component
class RespostaACsamDeModeracao implements RespostaACsam {

  private final ObjectProvider<CasosDeAbusoInfantil> casos;

  RespostaACsamDeModeracao(ObjectProvider<CasosDeAbusoInfantil> casos) {
    this.casos = Objects.requireNonNull(casos, "casos");
  }

  @Override
  public void registrar(UUID contaSuspeitaId, ImagemProcessada imagem, String classificacao) {
    Objects.requireNonNull(contaSuspeitaId, "contaSuspeitaId");
    Objects.requireNonNull(imagem, "imagem");
    casos.getObject().abrirAutomatico(new ContaId(contaSuspeitaId), imagem, classificacao);
  }
}
