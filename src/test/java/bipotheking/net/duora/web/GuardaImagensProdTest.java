package bipotheking.net.duora.web;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;

class GuardaImagensProdTest {

  @Test
  void aceitaModeracaoConfigurada() {
    assertThatCode(() -> new GuardaImagensProd(_ -> ModeracaoDeImagem.Veredito.LIBERADA))
        .doesNotThrowAnyException();
  }

  @Test
  void derrubaQuandoSemModeracaoDeImagemEmProducao() {
    assertThatThrownBy(() -> new GuardaImagensProd(new SemModeracaoDeImagem()))
        .isInstanceOf(IllegalStateException.class)
        .hasMessageContaining("duora.imagens.moderacao.provedor");
  }
}
