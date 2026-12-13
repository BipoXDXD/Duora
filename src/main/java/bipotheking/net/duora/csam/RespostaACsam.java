package bipotheking.net.duora.csam;

import bipotheking.net.duora.web.ImagemProcessada;
import java.util.Objects;
import java.util.UUID;
import java.util.function.Supplier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;

/**
 * Porta acionada quando há correspondência confirmada de hash CSAM: preserva o material isolado,
 * suspende a conta imediatamente e abre caso automático para reporte oficial.
 */
public interface RespostaACsam {

  Logger LOG = LoggerFactory.getLogger(RespostaACsam.class);

  void registrar(UUID contaSuspeitaId, ImagemProcessada imagem, String classificacao);

  /**
   * Contingência acionada se a preservação completa do material falhar (por exemplo, disco cheio),
   * garantindo que a conta suspeita ainda seja suspensa imediatamente.
   */
  default void suspenderPorFalha(UUID contaSuspeitaId) {}

  static Supplier<RespostaACsam> direto(RespostaACsam respostaACsam) {
    RespostaACsam validada = Objects.requireNonNull(respostaACsam, "respostaACsam");
    return () -> validada;
  }

  static Supplier<RespostaACsam> resolvedor(ObjectProvider<RespostaACsam> provedor) {
    ObjectProvider<RespostaACsam> validado = Objects.requireNonNull(provedor, "respostaACsam");
    // Resolvido sob demanda para permitir boot isolado nos módulos e testes unitários.
    return () ->
        validado
            .orderedStream()
            .findFirst()
            .orElseThrow(() ->
                new IllegalStateException(
                    "RespostaACsam indisponível para registrar correspondência CSAM"));
  }

  /**
   * Tenta preservar, suspender e abrir caso; se a preservação falhar (disco/BD), aciona a suspensão
   * isolada de contingência antes de devolver ao chamador.
   */
  static void registrarOuSuspender(
      Supplier<RespostaACsam> provedor,
      UUID contaSuspeitaId,
      ImagemProcessada imagem,
      String classificacao) {
    RespostaACsam resposta = Objects.requireNonNull(provedor, "provedor").get();
    try {
      resposta.registrar(contaSuspeitaId, imagem, classificacao);
    } catch (RuntimeException erro) {
      LOG.error(
          "Falha ao preservar evidência de correspondência CSAM ({}); tentando suspensão de contingência",
          erro.getClass().getSimpleName());
      try {
        resposta.suspenderPorFalha(contaSuspeitaId);
      } catch (RuntimeException falhaSuspensao) {
        erro.addSuppressed(falhaSuspensao);
        throw erro;
      }
    }
  }
}
