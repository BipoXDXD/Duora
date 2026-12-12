package bipotheking.net.duora.perfil;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import bipotheking.net.duora.nucleo.ErroDeNegocio;
import bipotheking.net.duora.nucleo.Idioma;
import java.util.Arrays;
import java.util.List;
import java.util.Set;
import java.util.stream.Stream;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.NullSource;

class IdiomasFaladosTest {

  private static final IdiomasFalados PORTUGUES = IdiomasFalados.de(List.of(Idioma.PT));
  private static final IdiomasFalados INGLES = IdiomasFalados.de(List.of(Idioma.EN));
  private static final IdiomasFalados OS_DOIS = IdiomasFalados.de(List.of(Idioma.EN, Idioma.PT));

  @Test
  void emComumSaoOsDosDois() {
    assertThat(INGLES.emComum(PORTUGUES)).isEmpty();
    assertThat(INGLES.emComum(OS_DOIS)).containsExactly(Idioma.EN);
    assertThat(OS_DOIS.emComum(PORTUGUES)).containsExactly(Idioma.PT);
  }

  @Test
  void ordemESempreADoEnum() {
    assertThat(OS_DOIS.valores()).containsExactly(Idioma.PT, Idioma.EN);
    assertThat(OS_DOIS).isEqualTo(IdiomasFalados.de(List.of(Idioma.PT, Idioma.EN)));
  }

  @Test
  void colunasViramOConjunto() {
    assertThat(IdiomasFalados.deColunas(false, true)).isEqualTo(PORTUGUES);
    assertThat(IdiomasFalados.deColunas(true, false)).isEqualTo(INGLES);
    assertThat(IdiomasFalados.deColunas(true, true)).isEqualTo(OS_DOIS);
  }

  @ParameterizedTest
  @NullSource
  @MethodSource("invalidas")
  void listaInvalidaERecusadaComOCodigoDoContrato(@Nullable List<Idioma> brutos) {
    assertThatThrownBy(() -> IdiomasFalados.de(brutos))
        .isInstanceOfSatisfying(
            ErroDeNegocio.class,
            erro -> assertThat(erro.codigo()).isEqualTo(CodigoPerfil.IDIOMAS_INVALIDOS));
  }

  @Test
  void conjuntoVazioNaoExiste() {
    assertThatThrownBy(() -> new IdiomasFalados(Set.of()))
        .isInstanceOf(IllegalArgumentException.class);
  }

  private static Stream<List<Idioma>> invalidas() {
    return Stream.of(
        List.of(), List.of(Idioma.PT, Idioma.PT), Arrays.asList(Idioma.PT, (Idioma) null));
  }
}
