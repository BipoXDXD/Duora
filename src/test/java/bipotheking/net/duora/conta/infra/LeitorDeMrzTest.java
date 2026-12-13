package bipotheking.net.duora.conta.infra;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDate;
import java.util.Arrays;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class LeitorDeMrzTest {

  private static final LocalDate HOJE = LocalDate.of(2026, 12, 12);
  private static final int[] PESOS = {7, 3, 1};

  @Test
  void lePassaporteTd3OficialIcao() {
    List<String> linhas =
        List.of(
            "P<UTOERIKSSON<<ANNA<MARIA<<<<<<<<<<<<<<<<<<<",
            "L898902C36UTO7408122F1204159ZE184226B<<<<<10");

    assertThat(LeitorDeMrz.lerDataDeNascimento(linhas, HOJE)).contains(LocalDate.of(1974, 8, 12));
  }

  @Test
  void leDocumentoTd1OficialIcao() {
    List<String> linhas =
        List.of(
            "I<UTOD231458907<<<<<<<<<<<<<<<",
            "7408122F1204159UTO<<<<<<<<<<<6",
            "ERIKSSON<<ANNA<MARIA<<<<<<<<<<");

    assertThat(LeitorDeMrz.lerDataDeNascimento(linhas, HOJE)).contains(LocalDate.of(1974, 8, 12));
  }

  @Test
  void leDocumentoTd2OficialIcao() {
    List<String> linhas =
        List.of("I<UTOERIKSSON<<ANNA<MARIA<<<<<<<<<<<", "D231458907UTO7408122F1204159<<<<<<<6");

    assertThat(LeitorDeMrz.lerDataDeNascimento(linhas, HOJE)).contains(LocalDate.of(1974, 8, 12));
  }

  @Test
  void leTextoBrutoComQuebrasWindowsEspacosInternosELinhasExtrasDeOcr() {
    String textoBruto =
        "PASSPORT\r\n"
            + "P<UTO ERIKSSON<<ANNA<MARIA <<<<<<<<<<<<<<<<<<<\r\n"
            + "L898902C36 UTO 740812 2 F 120415 9 ZE184226B<<<<<10\r\n"
            + "BRAZIL";

    assertThat(LeitorDeMrz.lerDataDeNascimento(textoBruto, HOJE))
        .contains(LocalDate.of(1974, 8, 12));
  }

  @Test
  void leTd3Td1ETd2ConcatenadosEmTextoBruto() {
    String td3 =
        "P<UTOERIKSSON<<ANNA<MARIA<<<<<<<<<<<<<<<<<<<"
            + "L898902C36UTO7408122F1204159ZE184226B<<<<<10";
    String td1 =
        "I<UTOD231458907<<<<<<<<<<<<<<<"
            + "7408122F1204159UTO<<<<<<<<<<<6"
            + "ERIKSSON<<ANNA<MARIA<<<<<<<<<<";
    String td2 = "I<UTOERIKSSON<<ANNA<MARIA<<<<<<<<<<<" + "D231458907UTO7408122F1204159<<<<<<<6";

    assertThat(LeitorDeMrz.lerDataDeNascimento(td3, HOJE)).contains(LocalDate.of(1974, 8, 12));
    assertThat(LeitorDeMrz.lerDataDeNascimento(td1, HOJE)).contains(LocalDate.of(1974, 8, 12));
    assertThat(LeitorDeMrz.lerDataDeNascimento(td2, HOJE)).contains(LocalDate.of(1974, 8, 12));
  }

  @Test
  void leTd3QuebradoEmFragmentosDeOcr() {
    List<String> linhas =
        List.of(
            "P<UTOERIKSSON<<ANNA<",
            "MARIA<<<<<<<<<<<<<<<<<<<",
            "L898902C36UTO7408122F1204159ZE184226B<<<<<10");

    assertThat(LeitorDeMrz.lerDataDeNascimento(linhas, HOJE)).contains(LocalDate.of(1974, 8, 12));
  }

  @ParameterizedTest
  @ValueSource(chars = {'M', 'F', '<'})
  void aceitaTodosOsCodigosDeSexoIcao(char sexo) {
    List<String> linhas = td3("900515", sexo, "301231");

    assertThat(LeitorDeMrz.lerDataDeNascimento(linhas, HOJE)).contains(LocalDate.of(1990, 5, 15));
  }

  @Test
  void resolveSeculoEmRelacaoAHoje() {
    assertThat(LeitorDeMrz.lerDataDeNascimento(td3("050615", 'M', "300101"), HOJE))
        .contains(LocalDate.of(2005, 6, 15));
    assertThat(LeitorDeMrz.lerDataDeNascimento(td3("261212", 'F', "300101"), HOJE))
        .contains(LocalDate.of(2026, 12, 12));
    assertThat(LeitorDeMrz.lerDataDeNascimento(td3("261213", '<', "300101"), HOJE))
        .contains(LocalDate.of(1926, 12, 13));
    assertThat(LeitorDeMrz.lerDataDeNascimento(td3("000229", 'M', "300101"), HOJE))
        .contains(LocalDate.of(2000, 2, 29));
    assertThat(LeitorDeMrz.lerDataDeNascimento(td3("280229", 'F', "300101"), HOJE))
        .contains(LocalDate.of(1928, 2, 29));
  }

  @Test
  void rejeitaAnoBissextoInexistenteEm1900QuandoCand2000EhMaiorQueHoje() {
    LocalDate antesDe2000 = LocalDate.of(1999, 12, 31);

    assertThat(LeitorDeMrz.lerDataDeNascimento(td3("000229", 'M', "100101"), antesDe2000))
        .isEmpty();
  }

  @Test
  void rejeitaChecksumInvalidoEmNascimentoOuExpiracao() {
    List<String> erroNascimento =
        List.of(
            "P<UTOERIKSSON<<ANNA<MARIA<<<<<<<<<<<<<<<<<<<",
            "L898902C36UTO7408123F1204159ZE184226B<<<<<10");
    List<String> erroExpiracao =
        List.of(
            "P<UTOERIKSSON<<ANNA<MARIA<<<<<<<<<<<<<<<<<<<",
            "L898902C36UTO7408122F1204158ZE184226B<<<<<10");

    assertThat(LeitorDeMrz.lerDataDeNascimento(erroNascimento, HOJE)).isEmpty();
    assertThat(LeitorDeMrz.lerDataDeNascimento(erroExpiracao, HOJE)).isEmpty();
  }

  @Test
  void rejeitaMenorQueEmNascimentoOuDigitoVerificador() {
    String nascComMenor = "90<515";
    List<String> td3NascMenor =
        List.of(
            "P<BRASILVA<<JOAO<<<<<<<<<<<<<<<<<<<<<<<<<<<<",
            "AB12345670BRA"
                + nascComMenor
                + digito(nascComMenor)
                + "M300101"
                + digito("300101")
                + "<<<<<<<<<<<<<<00");

    List<String> td3DigitoMenor =
        List.of(
            "P<BRASILVA<<JOAO<<<<<<<<<<<<<<<<<<<<<<<<<<<<",
            "AB12345670BRA900515<M300101" + digito("300101") + "<<<<<<<<<<<<<<00");

    assertThat(LeitorDeMrz.lerDataDeNascimento(td3NascMenor, HOJE)).isEmpty();
    assertThat(LeitorDeMrz.lerDataDeNascimento(td3DigitoMenor, HOJE)).isEmpty();
  }

  @Test
  void rejeitaDatasInexistentesNoCalendarioEmNascimentoOuExpiracao() {
    assertThat(LeitorDeMrz.lerDataDeNascimento(td3("900231", 'M', "300101"), HOJE)).isEmpty();
    assertThat(LeitorDeMrz.lerDataDeNascimento(td3("230229", 'M', "300101"), HOJE)).isEmpty();
    assertThat(LeitorDeMrz.lerDataDeNascimento(td3("900515", 'M', "250229"), HOJE)).isEmpty();
    assertThat(LeitorDeMrz.lerDataDeNascimento(td3("900515", 'M', "301301"), HOJE)).isEmpty();
  }

  @Test
  void aceitaExpiracaoEmAnoBissextoValido() {
    assertThat(LeitorDeMrz.lerDataDeNascimento(td3("900515", 'M', "240229"), HOJE))
        .contains(LocalDate.of(1990, 5, 15));
    assertThat(LeitorDeMrz.lerDataDeNascimento(td3("900515", 'M', "000229"), HOJE))
        .contains(LocalDate.of(1990, 5, 15));
  }

  @Test
  void rejeitaSexoInvalidoOuCaracteresForaDoCharsetMrz() {
    assertThat(LeitorDeMrz.lerDataDeNascimento(td3("900515", 'X', "300101"), HOJE)).isEmpty();
    assertThat(
            LeitorDeMrz.lerDataDeNascimento(
                List.of(
                    "P<utoeriksson<<anna<maria<<<<<<<<<<<<<<<<<<<",
                    "L898902C36UTO7408122F1204159ZE184226B<<<<<10"),
                HOJE))
        .isEmpty();
    assertThat(
            LeitorDeMrz.lerDataDeNascimento(
                List.of(
                    "P<UTOERIKSSON-ANNA<MARIA<<<<<<<<<<<<<<<<<<<<",
                    "L898902C36UTO7408122F1204159ZE184226B<<<<<10"),
                HOJE))
        .isEmpty();
  }

  @Test
  void rejeitaEntradasNulasVaziasComTamanhoIncorretoOuConflitantes() {
    assertThat(LeitorDeMrz.lerDataDeNascimento((String) null, HOJE)).isEmpty();
    assertThat(LeitorDeMrz.lerDataDeNascimento("   \n ", HOJE)).isEmpty();
    assertThat(LeitorDeMrz.lerDataDeNascimento((List<String>) null, HOJE)).isEmpty();
    assertThat(LeitorDeMrz.lerDataDeNascimento(List.of(), HOJE)).isEmpty();
    assertThat(LeitorDeMrz.lerDataDeNascimento(Arrays.asList((String) null, "abc"), HOJE))
        .isEmpty();
    assertThat(
            LeitorDeMrz.lerDataDeNascimento(
                List.of("L898902C36UTO7408122F1204159ZE184226B<<<<<10"), HOJE))
        .isEmpty();
    assertThat(
            LeitorDeMrz.lerDataDeNascimento(
                List.of("I<UTOD231458907<<<<<<<<<<<<<<<", "7408122F1204159UTO<<<<<<<<<<<6"), HOJE))
        .isEmpty();

    List<String> mrz1 = td3("900515", 'M', "300101");
    List<String> mrz2 = td3("850320", 'F', "310101");
    assertThat(
            LeitorDeMrz.lerDataDeNascimento(
                List.of(mrz1.get(0), mrz1.get(1), mrz2.get(0), mrz2.get(1)), HOJE))
        .isEmpty();
  }

  private static List<String> td3(String nasc, char sexo, String exp) {
    String linha1 = "P<BRASILVA<<JOAO<<<<<<<<<<<<<<<<<<<<<<<<<<<<";
    String linha2 =
        "AB12345670BRA" + nasc + digito(nasc) + sexo + exp + digito(exp) + "<<<<<<<<<<<<<<00";
    return List.of(linha1, linha2);
  }

  private static char digito(String campo) {
    int soma = 0;
    for (int i = 0; i < campo.length(); i++) {
      char c = campo.charAt(i);
      int valor;
      if (c >= '0' && c <= '9') {
        valor = c - '0';
      } else if (c >= 'A' && c <= 'Z') {
        valor = c - 'A' + 10;
      } else if (c == '<') {
        valor = 0;
      } else {
        throw new IllegalArgumentException("Caractere inválido: " + c);
      }
      soma += valor * PESOS[i % PESOS.length];
    }
    return (char) ('0' + (soma % 10));
  }
}
