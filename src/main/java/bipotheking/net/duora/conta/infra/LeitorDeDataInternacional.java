package bipotheking.net.duora.conta.infra;

import java.time.LocalDate;
import java.util.List;

/** Interpreta datas de nascimento internacionais e preserva ambiguidades DD/MM vs MM/DD. */
final class LeitorDeDataInternacional {

  private LeitorDeDataInternacional() {}

  static List<LocalDate> interpretar(String texto, LocalDate hoje) {
    return List.of();
  }
}
