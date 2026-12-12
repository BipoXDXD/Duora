package bipotheking.net.duora.conexao;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Roda de hora em hora, porque as 19h chegam em horas diferentes para cada fuso, e aos 5 minutos,
 * porque um disparo adiantado leria 18h59 e pularia o dia. Um registro por pessoa/dia no PostgreSQL
 * arbitra todas as JVMs do agendamento.
 */
@Component
@ConditionalOnProperty(name = "duora.agendamentos.habilitados", havingValue = "true")
public class ManipuladorDeLembrete {
  private final LembretesDeConversa lembretes;

  public ManipuladorDeLembrete(LembretesDeConversa lembretes) {
    this.lembretes = lembretes;
  }

  @Scheduled(cron = "0 5 * * * *", zone = "UTC")
  public void preparar() {
    lembretes.prepararAgora();
  }
}
