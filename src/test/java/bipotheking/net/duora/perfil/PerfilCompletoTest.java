package bipotheking.net.duora.perfil;

import static org.assertj.core.api.Assertions.assertThat;

import bipotheking.net.duora.conta.ContaId;
import bipotheking.net.duora.nucleo.Idioma;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class PerfilCompletoTest {

  @Test
  void aceitaIntencaoVaziaQueNaoSejaEnumSet() {
    PerfilCompleto perfil =
        new PerfilCompleto(
            new ContaId(UUID.randomUUID()),
            "Lia",
            30,
            Set.of(),
            "",
            Optional.empty(),
            Optional.empty(),
            Optional.empty(),
            false,
            IdiomasFalados.de(List.of(Idioma.PT)));

    assertThat(perfil.intencao()).isEmpty();
  }
}
