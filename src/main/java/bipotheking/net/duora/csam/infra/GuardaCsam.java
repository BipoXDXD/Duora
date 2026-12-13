package bipotheking.net.duora.csam.infra;

import bipotheking.net.duora.csam.ConfiguracaoCsam;
import bipotheking.net.duora.csam.ConfiguracaoCsam.Provedor;
import java.net.URI;
import java.util.Locale;
import java.util.regex.Pattern;
import org.jspecify.annotations.Nullable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.core.env.Environment;
import org.springframework.stereotype.Component;

/**
 * Garante no startup que, com {@code duora.imagens.csam.provedor=arachnid}, as credenciais são
 * válidas e a URL é segura contra SSRF e vazamento de Basic Auth. Em {@code prod}, exige host
 * oficial ({@code shield.projectarachnid.com}) em HTTPS e impede {@code aceitarClassificacaoTeste}.
 */
@Component
class GuardaCsam {

  static final String HOST_OFICIAL = "shield.projectarachnid.com";
  private static final Pattern IPV4 = Pattern.compile("^\\d{1,3}(?:\\.\\d{1,3}){3}$");

  GuardaCsam(ConfiguracaoCsam config) {
    validar(config, false);
  }

  @Autowired
  GuardaCsam(ConfiguracaoCsam config, Environment environment) {
    validar(config, environment.matchesProfiles("prod"));
  }

  static void validar(ConfiguracaoCsam config) {
    validar(config, false);
  }

  static void validar(ConfiguracaoCsam config, boolean producao) {
    if (config.provedor() != Provedor.ARACHNID) {
      return;
    }
    if (producao && config.aceitarClassificacaoTeste()) {
      throw new IllegalStateException(
          "duora.imagens.csam.aceitar-classificacao-teste não pode ser true em produção");
    }
    validarCredencial(config.usuario(), "duora.imagens.csam.usuario", true);
    validarCredencial(config.senha(), "duora.imagens.csam.senha", false);
    validarUrl(config.urlBase(), producao);
  }

  private static void validarCredencial(
      @Nullable String valor, String propriedade, boolean proibirDoisPontos) {
    if (valor == null
        || valor.isBlank()
        || valor.startsWith("${")
        || valor.chars().anyMatch(Character::isISOControl)
        || (proibirDoisPontos && valor.indexOf(':') >= 0)) {
      throw new IllegalStateException(
          propriedade + " ausente, em branco ou com caractere inválido");
    }
  }

  private static void validarUrl(@Nullable String urlBase, boolean producao) {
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
    String caminho = uri.getPath();
    if (esquema == null
        || host == null
        || host.isBlank()
        || uri.getUserInfo() != null
        || uri.getRawQuery() != null
        || uri.getRawFragment() != null
        || (caminho != null && !caminho.isEmpty() && !"/".equals(caminho))) {
      throw new IllegalStateException("duora.imagens.csam.url-base inválida");
    }
    String hostNormalizado = host.toLowerCase(Locale.ROOT);
    boolean https = "https".equalsIgnoreCase(esquema);
    if (producao) {
      if (!https || !HOST_OFICIAL.equals(hostNormalizado) || uri.getPort() != -1) {
        throw new IllegalStateException(
            "duora.imagens.csam.url-base em produção exige https://" + HOST_OFICIAL);
      }
      return;
    }
    boolean httpLocal =
        "http".equalsIgnoreCase(esquema)
            && ("127.0.0.1".equals(hostNormalizado) || "localhost".equals(hostNormalizado));
    if (httpLocal) {
      return;
    }
    if (!https || ehIpLiteral(hostNormalizado) || "localhost".equals(hostNormalizado)) {
      throw new IllegalStateException(
          "duora.imagens.csam.url-base deve usar https:// público (http:// só em localhost ou 127.0.0.1)");
    }
  }

  private static boolean ehIpLiteral(String host) {
    return IPV4.matcher(host).matches() || host.indexOf(':') >= 0;
  }
}
