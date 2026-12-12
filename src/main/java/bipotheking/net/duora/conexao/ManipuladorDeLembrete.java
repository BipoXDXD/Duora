package bipotheking.net.duora.conexao;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Roda a cada hora cheia, porque as 19h chegam em horas diferentes para cada fuso. Um registro por
 * pessoa/dia no PostgreSQL arbitra todas as JVMs do agendamento.
 */
@Component
@ConditionalOnProperty(name = "duora.agendamentos.habilitados", havingValue = "true")
public class ManipuladorDeLembrete {
  private final LembretesDeConversa lembretes;

  public ManipuladorDeLembrete(LembretesDeConversa lembretes) {
    this.lembretes = lembretes;
  }

  @Scheduled(cron = "0 0 * * * *", zone = "UTC")
  public void preparar() {
    lembretes.prepararAgora();
  }
}
