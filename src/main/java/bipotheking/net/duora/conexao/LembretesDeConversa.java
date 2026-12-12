package bipotheking.net.duora.conexao;

import bipotheking.net.duora.conexao.dominio.PendenciaDeConversa;
import bipotheking.net.duora.conta.ContaId;
import bipotheking.net.duora.notificacao.CoordenacaoDeAvisos;
import bipotheking.net.duora.notificacao.CoordenacaoDeAvisos.PendenciaDoAviso;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZonedDateTime;
import java.util.List;
import java.util.Optional;
import org.springframework.stereotype.Service;

/** Agrupa conversas sem alterar a quota de conexões ou criar cobranças por pessoa. */
@Service
public class LembretesDeConversa {
  /** A hora do lembrete no relógio da pessoa. */
  private static final int HORA_DO_LEMBRETE = 19;

  private final CoordenacaoDeAvisos coordenacao;

  public LembretesDeConversa(CoordenacaoDeAvisos coordenacao) {
    this.coordenacao = coordenacao;
  }

  public boolean reservarLembrete(
      ContaId destino, List<PendenciaDeConversa> pendencias, LocalDate dia, Instant agora) {
    return coordenacao.reservarLembrete(
        destino.valor(),
        pendencias.stream().map(p -> new PendenciaDoAviso(p.conexaoId(), p.id())).toList(),
        dia,
        agora);
  }

  /** Reserva o lembrete de quem está na hora das 19h agora; as outras ficam para a hora delas. */
  public int prepararAgora() {
    Optional<java.util.UUID> depois = Optional.empty();
    int reservados = 0;
    while (true) {
      var lote = coordenacao.candidatosDeLembrete(depois, 100);
      if (lote.isEmpty()) break;
      for (var candidato : lote) {
        if (candidato.pendencias().isEmpty() || candidato.fuso().isEmpty()) continue;
        Instant agora = coordenacao.agora();
        ZonedDateTime la = agora.atZone(candidato.fuso().get());
        if (la.getHour() == HORA_DO_LEMBRETE
            && coordenacao.reservarLembrete(
                candidato.destino(), candidato.pendencias(), la.toLocalDate(), agora)) reservados++;
      }
      depois = Optional.of(lote.getLast().destino());
    }
    return reservados;
  }
}
