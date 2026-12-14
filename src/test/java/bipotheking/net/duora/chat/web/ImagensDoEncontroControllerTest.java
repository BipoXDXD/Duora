package bipotheking.net.duora.chat.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import bipotheking.net.duora.chat.CodigoChat;
import bipotheking.net.duora.chat.ImagensDoEncontro;
import bipotheking.net.duora.conta.ContaId;
import bipotheking.net.duora.conta.EstadoConta;
import bipotheking.net.duora.conta.SessaoAtiva;
import bipotheking.net.duora.nucleo.ErroDeNegocio;
import bipotheking.net.duora.web.Variante;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.http.HttpStatus;
import org.springframework.mock.web.MockHttpServletResponse;

class ImagensDoEncontroControllerTest {

  @Test
  void rejeitaVarianteSuaveNoChatDoEncontro() {
    ImagensDoEncontro imagens = mock(ImagensDoEncontro.class);
    ImagensDoEncontroController controller = new ImagensDoEncontroController(imagens);
    SessaoAtiva sessao =
        new SessaoAtiva(
            UUID.randomUUID(), new ContaId(UUID.randomUUID()), EstadoConta.ATIVA, false);

    assertThatThrownBy(() ->
            controller.abrir(
                sessao, UUID.randomUUID().toString(), "suave", new MockHttpServletResponse()))
        .isInstanceOfSatisfying(
            ErroDeNegocio.class,
            erro -> assertThat(erro.codigo()).isEqualTo(CodigoChat.IMAGEM_INEXISTENTE));

    verifyNoInteractions(imagens);
  }

  @Test
  void aceitaNitidaEBorradaNoChatDoEncontro() {
    ImagensDoEncontro imagens = mock(ImagensDoEncontro.class);
    ImagensDoEncontroController controller = new ImagensDoEncontroController(imagens);
    UUID imagemId = UUID.randomUUID();
    SessaoAtiva sessao =
        new SessaoAtiva(
            UUID.randomUUID(), new ContaId(UUID.randomUUID()), EstadoConta.ATIVA, false);
    when(imagens.abrir(sessao, imagemId, Variante.NITIDA))
        .thenReturn(Optional.of(new ByteArrayResource(new byte[] {1, 2, 3})));
    when(imagens.abrir(sessao, imagemId, Variante.BORRADA))
        .thenReturn(Optional.of(new ByteArrayResource(new byte[] {4, 5, 6})));

    assertThat(
            controller
                .abrir(sessao, imagemId.toString(), "nitida", new MockHttpServletResponse())
                .getStatusCode())
        .isEqualTo(HttpStatus.OK);
    assertThat(
            controller
                .abrir(sessao, imagemId.toString(), "borrada", new MockHttpServletResponse())
                .getStatusCode())
        .isEqualTo(HttpStatus.OK);
  }
}
