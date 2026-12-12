package bipotheking.net.duora.csam.infra;

import bipotheking.net.duora.csam.ConfiguracaoCsam;
import bipotheking.net.duora.csam.ConfiguracaoCsam.Provedor;
import java.net.URI;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Component;

/**
 * Garante no startup que, com {@code duora.imagens.csam.provedor=arachnid}, as credenciais são
 * válidas (sem nulos, brancos, placeholders nem caracteres de controle) e a URL usa {@code
 * https://} (liberando {@code http://127.0.0.1} ou {@code http://localhost} apenas para testes
 * locais).
 */
@Component
class GuardaCsam {

  GuardaCsam(ConfiguracaoCsam config) {
    validar(config);
  }

  static void validar(ConfiguracaoCsam config) {
    if (config.provedor() != Provedor.ARACHNID) {
      return;
    }
    validarCredencial(config.usuario(), "duora.imagens.csam.usuario");
    validarCredencial(config.senha(), "duora.imagens.csam.senha");
    validarUrl(config.urlBase());
  }

  private static void validarCredencial(@Nullable String valor, String propriedade) {
    if (valor == null
        || valor.isBlank()
        || valor.startsWith("${")
        || valor.chars().anyMatch(Character::isISOControl)) {
      throw new IllegalStateException(
          propriedade + " ausente, em branco ou com caractere inválido");
    }
  }

  private static void validarUrl(@Nullable String urlBase) {
    if (urlBase == null || urlBase.isBlank()) {
      throw new IllegalStateException("duora.imagens.csam.url-base ausente");
    }
    URI uri;
    try {
      uri = URI.create(urlBase.trim());
    } catch (IllegalArgumentException e) {
      throw new IllegalStateException("duora.imagens.csam.url-base inválida");
    }
    String esquema = uri.getScheme();
    String host = uri.getHost();
    if (esquema == null || host == null || host.isBlank() || uri.getUserInfo() != null) {
      throw new IllegalStateException("duora.imagens.csam.url-base inválida");
    }
    boolean https = "https".equalsIgnoreCase(esquema);
    boolean httpLocal =
        "http".equalsIgnoreCase(esquema)
            && ("127.0.0.1".equals(host) || "localhost".equalsIgnoreCase(host));
    if (!https && !httpLocal) {
      throw new IllegalStateException(
          "duora.imagens.csam.url-base deve usar https:// (http:// só em localhost ou 127.0.0.1)");
    }
  }
}
