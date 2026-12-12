package bipotheking.net.duora.notificacao;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.time.ZoneId;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;

class HorarioDosAvisosTest {

  @ParameterizedTest
  @NullSource
  @ValueSource(strings = {"", "Marte/Olympus", "+03:00", "america/new_york"})
  void nomeDesconhecidoFicaComOPadrao(@Nullable String nome) {
    assertThat(HorarioDosAvisos.fuso(nome)).isEmpty();
    assertThat(HorarioDosAvisos.fusoOuPadrao(nome)).isEqualTo(ZoneId.of("America/Sao_Paulo"));
  }

  @ParameterizedTest
  @ValueSource(strings = {"Pacific/Auckland", "Asia/Calcutta", "UTC", "Etc/GMT+3"})
  void nomeIanaConhecidoVale(String nome) {
    assertThat(HorarioDosAvisos.fuso(nome)).contains(ZoneId.of(nome));
  }

  /** 12h30 UTC: 8h30 em Nova York no verão e 7h30 no inverno. */
  @Test
  void horarioDeVeraoMudaQuemEstaAcordado() {
    assertThat(HorarioDosAvisos.fusosPermitidos(Instant.parse("2027-07-10T12:30:00Z")))
        .contains("America/New_York", "Europe/Lisbon", "America/Sao_Paulo")
        .doesNotContain("Pacific/Auckland");
    assertThat(HorarioDosAvisos.fusosPermitidos(Instant.parse("2026-12-10T12:30:00Z")))
        .contains("Europe/Lisbon", "America/Sao_Paulo")
        .doesNotContain("America/New_York", "Pacific/Auckland");
  }
}
