package bipotheking.net.duora.chat;

import bipotheking.net.duora.chat.dominio.RepositorioDeImagensDoEncontro;
import bipotheking.net.duora.web.ArmazemDeImagens;
import java.util.Objects;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Remoção isolada de imagem do chat do encontro (registro e arquivos após commit da transação).
 * Separada de {@link ImagensDoEncontro} para que a moderação não crie ciclo de dependências ao
 * preservar material de abuso infantil.
 */
@Service
public class ExclusaoDeImagemDoEncontro {

  private final RepositorioDeImagensDoEncontro imagens;
  private final ArmazemDeImagens armazem;
  private final TransactionTemplate transacao;

  ExclusaoDeImagemDoEncontro(
      RepositorioDeImagensDoEncontro imagens,
      ArmazemDeImagens armazem,
      TransactionTemplate transacao) {
    this.imagens = Objects.requireNonNull(imagens, "imagens");
    this.armazem = Objects.requireNonNull(armazem, "armazem");
    this.transacao = Objects.requireNonNull(transacao, "transacao");
  }

  /** Apaga o registro da imagem no encontro e remove os arquivos após o commit da transação. */
  public void apagar(UUID imagemId) {
    Objects.requireNonNull(imagemId, "imagemId");
    if (TransactionSynchronizationManager.isActualTransactionActive()) {
      imagens.apagarPorId(imagemId);
      if (TransactionSynchronizationManager.isSynchronizationActive()) {
        TransactionSynchronizationManager.registerSynchronization(
            new TransactionSynchronization() {
              @Override
              public void afterCommit() {
                armazem.apagar(ImagensDoEncontro.CATEGORIA, imagemId);
              }
            });
      }
    } else {
      transacao.executeWithoutResult(_ -> imagens.apagarPorId(imagemId));
      armazem.apagar(ImagensDoEncontro.CATEGORIA, imagemId);
    }
  }
}
