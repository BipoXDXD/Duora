package bipotheking.net.duora.web;

import java.util.Objects;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

/** Em produção, derruba o boot se a moderação automática de imagens estiver desligada. */
@Component
@Profile("prod")
class GuardaImagensProd {

  GuardaImagensProd(ModeracaoDeImagem moderacao) {
    if (!Objects.requireNonNull(moderacao, "moderacao").configurada()) {
      throw new IllegalStateException(
          "duora.imagens.moderacao.provedor não pode estar desligado em produção");
    }
  }
}
