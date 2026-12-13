package bipotheking.net.duora.conta.infra;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDate;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

class LeitorDeDataInternacionalTest {

  private static final LocalDate HOJE = LocalDate.of(2026, 12, 12);

  @ParameterizedTest
  @NullAndEmptySource
  @ValueSource(
      strings = {
        "   ",
        "\t\n",
        "01/02/03",
        "15/05/90",
        "90-05-15",
        "15 MAY 90",
        "31/12/1899",
        "1899-12-31",
        "31 DEC 1899",
        "13/12/2026",
        "2026-12-13",
        "13 DEC 2026",
        "31/02/1990",
        "29/02/2023",
        "29/02/1900",
        "1990-13-01",
        "1990-15-05",
        "10 JAN/FEB 1990",
        "Nascido em 15/05/1990",
        "15/05/1990 ok"
      })
  void rejeitaEntradasInvalidasOuForaDoIntervalo(String texto) {
    assertThat(LeitorDeDataInternacional.interpretar(texto, HOJE)).isEmpty();
  }

  @ParameterizedTest
  @ValueSource(
      strings = {
        "1990-05-15",
        "1990/05/15",
        "1990.05.15",
        "19900515",
        "1990-05-15T00:00:00",
        "1990-05-15T00:00:00.000Z"
      })
  void interpretaFormatosIsoECompacto(String texto) {
    assertThat(LeitorDeDataInternacional.interpretar(texto, HOJE))
        .containsExactly(LocalDate.of(1990, 5, 15));
  }

  @Test
  void aceitaLimitesExatosDe1900EHoje() {
    assertThat(LeitorDeDataInternacional.interpretar("1900-01-01", HOJE))
        .containsExactly(LocalDate.of(1900, 1, 1));
    assertThat(LeitorDeDataInternacional.interpretar("12/12/2026", HOJE))
        .containsExactly(LocalDate.of(2026, 12, 12));
    assertThat(LeitorDeDataInternacional.interpretar("29/02/2024", HOJE))
        .containsExactly(LocalDate.of(2024, 2, 29));
  }

  @ParameterizedTest
  @CsvSource({
    "15 JAN 1990, 1990-01-15",
    "15 January 1990, 1990-01-15",
    "'Jan 15, 1990', 1990-01-15",
    "1990 JAN 15, 1990-01-15",
    "15 de janeiro de 1990, 1990-01-15",
    "15 de enero de 1990, 1990-01-15",
    "15 ENE 1990, 1990-01-15",
    "15 GEN 1990, 1990-01-15",
    "15 Jänner 1990, 1990-01-15",
    "15 FEV 1990, 1990-02-15",
    "15 FÉV 1990, 1990-02-15",
    "15 février 1990, 1990-02-15",
    "15. März 1990, 1990-03-15",
    "15 MAERZ 1990, 1990-03-15",
    "15 MRZ 1990, 1990-03-15",
    "15 de março de 1990, 1990-03-15",
    "15 ABR 1990, 1990-04-15",
    "15 AVR 1990, 1990-04-15",
    "15 de maio de 1990, 1990-05-15",
    "15 mayo 1990, 1990-05-15",
    "15 MAG 1990, 1990-05-15",
    "15 JUIN 1990, 1990-06-15",
    "15 GIU 1990, 1990-06-15",
    "15 JUIL 1990, 1990-07-15",
    "15 LUG 1990, 1990-07-15",
    "15 AGO 1990, 1990-08-15",
    "15 août 1990, 1990-08-15",
    "15 SET 1990, 1990-09-15",
    "15 SEPT 1990, 1990-09-15",
    "15 SEPT. 1990, 1990-09-15",
    "15 OUT 1990, 1990-10-15",
    "15 OKT 1990, 1990-10-15",
    "15 OTT 1990, 1990-10-15",
    "15 NOV 1990, 1990-11-15",
    "15 DEZ 1990, 1990-12-15",
    "15 DÉC 1990, 1990-12-15",
    "15 DIC 1990, 1990-12-15"
  })
  void interpretaMesesEmSeisIdiomasComCaseEAcentos(String texto, String esperado) {
    assertThat(LeitorDeDataInternacional.interpretar(texto, HOJE))
        .containsExactly(LocalDate.parse(esperado));
  }

  @ParameterizedTest
  @ValueSource(
      strings = {
        "10 MAI/MAY 1990",
        "10 MAY / MAI 1990",
        "10-MAI/MAY-1990",
        "10/MAY/1990",
        "10.MAI.1990",
        "MAI/MAY 10, 1990",
        "1990-MAI/MAY-10",
        "1990 MAY 10"
      })
  void interpretaFormatosBilinguesESeparadoresDiversos(String texto) {
    assertThat(LeitorDeDataInternacional.interpretar(texto, HOJE))
        .containsExactly(LocalDate.of(1990, 5, 10));
  }

  @ParameterizedTest
  @ValueSource(
      strings = {
        "25/05/1990",
        "25-05-1990",
        "25.05.1990",
        "25. 05. 1990",
        "25 05 1990",
        "05/25/1990",
        "05-25-1990",
        "05.25.1990"
      })
  void interpretaNumericaInequivocaComoListaUnitaria(String texto) {
    assertThat(LeitorDeDataInternacional.interpretar(texto, HOJE))
        .containsExactly(LocalDate.of(1990, 5, 25));
  }

  @Test
  void deduplicaQuandoDiaEMesSaoIguais() {
    assertThat(LeitorDeDataInternacional.interpretar("05/05/1990", HOJE))
        .containsExactly(LocalDate.of(1990, 5, 5));
  }

  @ParameterizedTest
  @ValueSource(
      strings = {
        "04/05/1990",
        "04-05-1990",
        "04.05.1990",
        "04. 05. 1990",
        "04 05 1990",
        "4/5/1990"
      })
  void preservaAmbiguidadeEmOrdemDdMmDepoisMmDd(String texto) {
    assertThat(LeitorDeDataInternacional.interpretar(texto, HOJE))
        .containsExactly(LocalDate.of(1990, 5, 4), LocalDate.of(1990, 4, 5));
  }

  @Test
  void filtraCandidataFuturaEmDataNumericaAmbigua() {
    LocalDate hojeEm2026 = LocalDate.of(2026, 6, 1);

    assertThat(LeitorDeDataInternacional.interpretar("10/05/2026", hojeEm2026))
        .containsExactly(LocalDate.of(2026, 5, 10));
    assertThat(LeitorDeDataInternacional.interpretar("10/05/2026", LocalDate.of(2026, 4, 1)))
        .isEmpty();
  }

  @Test
  void rejeitaTextoAcimaDoLimiteDeTamanho() {
    String enorme = "1990-05-25" + " ".repeat(200);

    assertThat(LeitorDeDataInternacional.interpretar(enorme, HOJE)).isEmpty();
  }
}
