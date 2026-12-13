package bipotheking.net.duora.csam;

import java.time.Duration;
import org.jspecify.annotations.Nullable;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * Configuração da verificação de hashes CSAM ({@code duora.imagens.csam.*}). Credenciais vêm por
 * ambiente ou {@code configtree} em produção; {@link #toString()} nunca expõe usuário ou senha.
 */
@ConfigurationProperties("duora.imagens.csam")
public record ConfiguracaoCsam(
    @DefaultValue("nenhum") Provedor provedor,
    @DefaultValue("https://shield.projectarachnid.com") String urlBase,
    @Nullable String usuario,
    @Nullable String senha,
    @DefaultValue("PT3S") Duration timeoutConexao,
    @DefaultValue("PT5S") Duration timeoutLeitura,
    @DefaultValue("false") boolean aceitarClassificacaoTeste) {

  public enum Provedor {
    NENHUM,
    ARACHNID
  }

  public ConfiguracaoCsam {
    if (provedor == null) {
      throw new IllegalArgumentException("duora.imagens.csam.provedor é obrigatório");
    }
    if (urlBase == null) {
      throw new IllegalArgumentException("duora.imagens.csam.url-base é obrigatório");
    }
    if (timeoutConexao == null || timeoutConexao.isNegative() || timeoutConexao.isZero()) {
      throw new IllegalArgumentException("duora.imagens.csam.timeout-conexao precisa ser positivo");
    }
    if (timeoutLeitura == null || timeoutLeitura.isNegative() || timeoutLeitura.isZero()) {
      throw new IllegalArgumentException("duora.imagens.csam.timeout-leitura precisa ser positivo");
    }
  }

  @Override
  public String toString() {
    return "ConfiguracaoCsam[provedor="
        + provedor
        + ", urlBase="
        + urlBase
        + ", usuario=***, senha=***, aceitarClassificacaoTeste="
        + aceitarClassificacaoTeste
        + "]";
  }
}
