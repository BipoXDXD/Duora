package bipotheking.net.duora.perfil;

import bipotheking.net.duora.csam.VerificacaoDeCsam;
import bipotheking.net.duora.nucleo.ErroDeNegocio;
import bipotheking.net.duora.web.CodigoWeb;
import bipotheking.net.duora.web.ImagemProcessada;
import bipotheking.net.duora.web.ModeracaoDeImagem;
import bipotheking.net.duora.web.ModeracaoDeImagem.Veredito;
import bipotheking.net.duora.web.ProcessadorDeImagem;
import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.Meter.MeterProvider;
import io.micrometer.core.instrument.MeterRegistry;
import java.io.ByteArrayInputStream;
import java.util.Locale;
import java.util.Objects;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

/**
 * Processa a foto enviada, verifica hash CSAM antes da moderação visual e passa a nítida pela
 * moderação automática, fora de transação (os passos podem levar segundos). Só {@link
 * Veredito#LIBERADA} libera a foto; uma moderação que lança vale como {@link
 * Veredito#INDISPONIVEL}. Conta cada veredito visual em {@code duora.imagens.moderacao}, com a tag
 * {@code resultado}.
 */
@Component
class TriagemDeFoto {

  static final String MENSAGEM_INDISPONIVEL =
      "Não conseguimos processar a foto agora. Tente de novo em alguns minutos.";

  private static final Logger LOG = LoggerFactory.getLogger(TriagemDeFoto.class);

  private final ProcessadorDeImagem processador;
  private final ModeracaoDeImagem moderacao;
  private final VerificacaoDeCsam verificacaoDeCsam;
  private final MeterProvider<Counter> vereditos;

  TriagemDeFoto(
      ProcessadorDeImagem processador, ModeracaoDeImagem moderacao, MeterRegistry metricas) {
    this(processador, moderacao, _ -> new VerificacaoDeCsam.Resultado.Limpa(), metricas);
  }

  @Autowired
  TriagemDeFoto(
      ProcessadorDeImagem processador,
      ModeracaoDeImagem moderacao,
      VerificacaoDeCsam verificacaoDeCsam,
      MeterRegistry metricas) {
    this.processador = Objects.requireNonNull(processador);
    this.moderacao = Objects.requireNonNull(moderacao);
    this.verificacaoDeCsam = Objects.requireNonNull(verificacaoDeCsam);
    this.vereditos =
        Counter.builder("duora.imagens.moderacao")
            .description("Vereditos da moderação automática das fotos enviadas")
            .withRegistry(metricas);
  }

  /**
   * @throws ErroDeNegocio as recusas do {@link ProcessadorDeImagem} ou {@code
   *     PROCESSAMENTO_INDISPONIVEL} quando a verificação CSAM está indisponível
   */
  FotoTriada triar(byte[] arquivo) {
    ImagemProcessada imagem = processador.processar(new ByteArrayInputStream(arquivo));
    try {
      return switch (avaliarCsam(imagem)) {
        case VerificacaoDeCsam.Resultado.Correspondencia(String classificacao) ->
            new FotoTriada.CsamDetectado(imagem, classificacao);
        case VerificacaoDeCsam.Resultado.Indisponivel _ ->
            throw new ErroDeNegocio(CodigoWeb.PROCESSAMENTO_INDISPONIVEL, MENSAGEM_INDISPONIVEL);
        case VerificacaoDeCsam.Resultado.Limpa _ ->
            new FotoTriada.Aceita(imagem, moderar(imagem) == Veredito.LIBERADA);
      };
    } catch (RuntimeException erro) {
      imagem.close();
      throw erro;
    }
  }

  private VerificacaoDeCsam.Resultado avaliarCsam(ImagemProcessada imagem) {
    try {
      return verificacaoDeCsam.avaliar(imagem.paraModeracao());
    } catch (RuntimeException erro) {
      LOG.warn(
          "A verificação CSAM de uma foto falhou ({}): envio recusado",
          erro.getClass().getSimpleName());
      return new VerificacaoDeCsam.Resultado.Indisponivel();
    }
  }

  private Veredito moderar(ImagemProcessada imagem) {
    Veredito veredito;
    try {
      veredito = moderacao.avaliar(imagem.paraModeracao());
    } catch (RuntimeException erro) {
      LOG.warn(
          "A moderação de uma foto falhou ({}): fica para a revisão humana",
          erro.getClass().getSimpleName());
      veredito = Veredito.INDISPONIVEL;
    }
    vereditos.withTags("resultado", veredito.name().toLowerCase(Locale.ROOT)).increment();
    return veredito;
  }

  /** Resultado da triagem fora de transação. Fechar apaga os temporários da imagem. */
  sealed interface FotoTriada extends AutoCloseable {

    ImagemProcessada imagem();

    @Override
    default void close() {
      imagem().close();
    }

    /**
     * Foto sem correspondência CSAM e avaliada pela moderação visual.
     *
     * @param liberada se a moderação automática a liberou (só então ela entra aprovada)
     */
    record Aceita(ImagemProcessada imagem, boolean liberada) implements FotoTriada {}

    /** Foto com correspondência na verificação CSAM; não deve seguir para moderação nem perfil. */
    record CsamDetectado(ImagemProcessada imagem, String classificacao) implements FotoTriada {}
  }
}
