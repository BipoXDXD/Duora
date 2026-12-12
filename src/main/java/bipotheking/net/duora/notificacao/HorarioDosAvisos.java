package bipotheking.net.duora.notificacao;

import java.time.Instant;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;
import org.jspecify.annotations.Nullable;

/**
 * Quando um aviso de push pode sair: das 8h às 22h no fuso da pessoa, com o horário de verão dela.
 * Sem fuso conhecido, vale São Paulo. As regras de fuso são sempre as do Java: o PostgreSQL só
 * compara nomes, e um nome que ele não conhece não derruba a consulta.
 */
public final class HorarioDosAvisos {

  public static final ZoneId FUSO_PADRAO = ZoneId.of("America/Sao_Paulo");

  private static final LocalTime INICIO = LocalTime.of(8, 0);
  private static final LocalTime FIM = LocalTime.of(22, 0);
  private static final Set<String> CONHECIDOS = Set.copyOf(ZoneId.getAvailableZoneIds());

  private HorarioDosAvisos() {}

  /** O fuso de nome IANA conhecido; vazio para ausente ou qualquer outro texto. */
  public static Optional<ZoneId> fuso(@Nullable String nome) {
    return Optional.ofNullable(nome).filter(CONHECIDOS::contains).map(ZoneId::of);
  }

  public static ZoneId fusoOuPadrao(@Nullable String nome) {
    return fuso(nome).orElse(FUSO_PADRAO);
  }

  /** Das 8h, inclusive, às 22h, exclusive. */
  public static boolean permitido(Instant agora, ZoneId fuso) {
    LocalTime hora = agora.atZone(fuso).toLocalTime();
    return !hora.isBefore(INICIO) && hora.isBefore(FIM);
  }

  /** Os nomes de todos os fusos em que um aviso pode sair em {@code agora}. */
  public static Set<String> fusosPermitidos(Instant agora) {
    return CONHECIDOS.stream()
        .filter(nome -> permitido(agora, ZoneId.of(nome)))
        .collect(Collectors.toUnmodifiableSet());
  }
}
