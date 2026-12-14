package bipotheking.net.duora.piloto.dominio;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;

class TotaisTest {

  @Test
  void somaTodosOsNoveCampos() {
    Totais primeiro = new Totais(10, 4, 2, 5, 3, 1, 2, 2, 1);
    Totais segundo = new Totais(7, 3, 1, 2, 4, 5, 3, 1, 1);

    Totais resultado = primeiro.somar(segundo);

    assertThat(resultado).isEqualTo(new Totais(17, 7, 3, 7, 7, 6, 5, 3, 2));
  }

  @Test
  void somarComZerosPreservaIdentidade() {
    Totais base = new Totais(12, 5, 3, 6, 2, 1, 4, 3, 2);
    Totais zerados = new Totais(0, 0, 0, 0, 0, 0, 0, 0, 0);

    assertThat(base.somar(zerados)).isEqualTo(base);
    assertThat(zerados.somar(base)).isEqualTo(base);
  }

  @Test
  void somarComNuloLancaNullPointerException() {
    Totais base = new Totais(1, 0, 0, 0, 0, 0, 0, 0, 0);

    assertThatThrownBy(() -> base.somar(null)).isInstanceOf(NullPointerException.class);
  }

  @Test
  void somarComOverflowLancaArithmeticException() {
    Totais limite = new Totais(Long.MAX_VALUE, 0, 0, 0, 0, 0, 0, 0, 0);
    Totais incremento = new Totais(1, 0, 0, 0, 0, 0, 0, 0, 0);

    assertThatThrownBy(() -> limite.somar(incremento)).isInstanceOf(ArithmeticException.class);
  }
}
