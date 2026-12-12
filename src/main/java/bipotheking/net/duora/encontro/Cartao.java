package bipotheking.net.duora.encontro;

import bipotheking.net.duora.perfil.FotoId;
import bipotheking.net.duora.perfil.IdiomasFalados;
import java.util.Objects;
import java.util.Optional;

/**
 * O que o encontro guarda do perfil de quem entra, além do apelido, e mostra ao par até o fim: uma
 * edição no meio do encontro não muda o cartão.
 */
record Cartao(Optional<FotoId> foto, Optional<IdiomasFalados> idiomas) {

  static final Cartao VAZIO = new Cartao(Optional.empty(), Optional.empty());

  Cartao {
    Objects.requireNonNull(foto, "foto");
    Objects.requireNonNull(idiomas, "idiomas");
  }
}
