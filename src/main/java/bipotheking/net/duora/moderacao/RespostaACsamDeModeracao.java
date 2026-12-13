package bipotheking.net.duora.moderacao;

import bipotheking.net.duora.conta.ContaId;
import bipotheking.net.duora.conta.GuardaAntesDeRevogarSessoes;
import bipotheking.net.duora.conta.SuspensaoDeContas;
import bipotheking.net.duora.csam.RespostaACsam;
import bipotheking.net.duora.web.ImagemProcessada;
import java.util.Objects;
import java.util.UUID;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Conecta a detecção automática de hash CSAM à abertura imediata de caso isolado e suspensão da
 * conta suspeita em {@link CasosDeAbusoInfantil}, com contingência de suspensão isolada se a
 * gravação do material falhar.
 */
@Component
class RespostaACsamDeModeracao implements RespostaACsam {

  private final ObjectProvider<CasosDeAbusoInfantil> casos;
  private final ObjectProvider<GuardaAntesDeRevogarSessoes> guarda;
  private final ObjectProvider<SuspensaoDeContas> suspensao;
  private final TransactionTemplate transacaoAParte;

  RespostaACsamDeModeracao(
      ObjectProvider<CasosDeAbusoInfantil> casos,
      ObjectProvider<GuardaAntesDeRevogarSessoes> guarda,
      ObjectProvider<SuspensaoDeContas> suspensao,
      PlatformTransactionManager gerenciadorDeTransacao) {
    this.casos = Objects.requireNonNull(casos, "casos");
    this.guarda = Objects.requireNonNull(guarda, "guarda");
    this.suspensao = Objects.requireNonNull(suspensao, "suspensao");
    this.transacaoAParte =
        new TransactionTemplate(
            Objects.requireNonNull(gerenciadorDeTransacao, "gerenciadorDeTransacao"));
    this.transacaoAParte.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
  }

  @Override
  public void registrar(UUID contaSuspeitaId, ImagemProcessada imagem, String classificacao) {
    Objects.requireNonNull(contaSuspeitaId, "contaSuspeitaId");
    Objects.requireNonNull(imagem, "imagem");
    casos.getObject().abrirAutomatico(new ContaId(contaSuspeitaId), imagem, classificacao);
  }

  @Override
  public void suspenderPorFalha(UUID contaSuspeitaId) {
    ContaId conta = new ContaId(Objects.requireNonNull(contaSuspeitaId, "contaSuspeitaId"));
    transacaoAParte.executeWithoutResult(_ -> {
      guarda.getObject().travar(conta);
      suspensao.getObject().suspender(conta, "suspeita de abuso infantil");
    });
  }
}
