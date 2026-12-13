package bipotheking.net.duora.conta.infra;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

/** Leitor de data de nascimento em zona legível por máquina (ICAO 9303: TD1, TD2 e TD3). */
final class LeitorDeMrz {

  private LeitorDeMrz() {}

  static Optional<LocalDate> lerDataDeNascimento(List<String> linhas, LocalDate hoje) {
    return Optional.empty();
  }

  static Optional<LocalDate> lerDataDeNascimento(String textoBruto, LocalDate hoje) {
    return Optional.empty();
  }
}
