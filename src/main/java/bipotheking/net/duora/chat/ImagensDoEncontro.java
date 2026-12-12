package bipotheking.net.duora.chat;

import bipotheking.net.duora.chat.dominio.ImagemDoEncontro;
import bipotheking.net.duora.chat.dominio.MensagemDoEncontro;
import bipotheking.net.duora.chat.dominio.RepositorioDeImagensDoEncontro;
import bipotheking.net.duora.chat.dominio.RepositorioDeMensagensDoEncontro;
import bipotheking.net.duora.conta.ContaId;
import bipotheking.net.duora.conta.ContaIndisponivel;
import bipotheking.net.duora.conta.EstadoConta;
import bipotheking.net.duora.conta.LimitesDeContaNova;
import bipotheking.net.duora.conta.SessaoAtiva;
import bipotheking.net.duora.conta.Sessoes;
import bipotheking.net.duora.conta.TipoDeLimiteNovo;
import bipotheking.net.duora.csam.RespostaACsam;
import bipotheking.net.duora.csam.VerificacaoDeCsam;
import bipotheking.net.duora.encontro.CodigoEncontro;
import bipotheking.net.duora.encontro.ConsultaDeEncontros;
import bipotheking.net.duora.encontro.SituacaoDoEncontro;
import bipotheking.net.duora.eventos.CanalDeEventos;
import bipotheking.net.duora.eventos.Envio;
import bipotheking.net.duora.eventos.Evento;
import bipotheking.net.duora.nucleo.ErroDeNegocio;
import bipotheking.net.duora.nucleo.GeradorDeIds;
import bipotheking.net.duora.web.ArmazemDeImagens;
import bipotheking.net.duora.web.CodigoWeb;
import bipotheking.net.duora.web.ImagemProcessada;
import bipotheking.net.duora.web.LimiteDeTaxa;
import bipotheking.net.duora.web.ModeracaoDeImagem;
import bipotheking.net.duora.web.ProcessadorDeImagem;
import bipotheking.net.duora.web.Variante;
import java.io.ByteArrayInputStream;
import java.io.UncheckedIOException;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Supplier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Service;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Envio, leitura restrita e ocultação de imagens no chat do encontro em andamento com consentimento
 * mútuo dos dois participantes.
 */
@Service
public class ImagensDoEncontro {

  static final String CATEGORIA = "encontro";
  private static final Logger LOG = LoggerFactory.getLogger(ImagensDoEncontro.class);
  private static final String REGRA_LIMITE = "imagem-encontro";
  private static final String MENSAGEM_INDISPONIVEL =
      "Não conseguimos processar a imagem agora. Tente de novo em alguns minutos.";

  private final RepositorioDeImagensDoEncontro imagens;
  private final RepositorioDeMensagensDoEncontro mensagens;
  private final ConsultaDeEncontros encontros;
  private final Sessoes sessoes;
  private final LimiteDeTaxa limiteDeTaxa;
  private final LimitesDeContaNova limitesDeContaNova;
  private final ProcessadorDeImagem processador;
  private final ModeracaoDeImagem moderacao;
  private final VerificacaoDeCsam verificacaoDeCsam;
  private final ContaIndisponivel contaIndisponivel;
  private final Supplier<RespostaACsam> respostaACsam;
  private final ArmazemDeImagens armazem;
  private final CanalDeEventos canalDeEventos;
  private final GeradorDeIds geradorDeIds;
  private final Clock relogio;
  private final TransactionTemplate transacao;
  private final TransactionTemplate transacaoAParte;

  ImagensDoEncontro(
      RepositorioDeImagensDoEncontro imagens,
      RepositorioDeMensagensDoEncontro mensagens,
      ConsultaDeEncontros encontros,
      Sessoes sessoes,
      LimiteDeTaxa limiteDeTaxa,
      LimitesDeContaNova limitesDeContaNova,
      ProcessadorDeImagem processador,
      ModeracaoDeImagem moderacao,
      ArmazemDeImagens armazem,
      CanalDeEventos canalDeEventos,
      GeradorDeIds geradorDeIds,
      Clock relogio,
      TransactionTemplate transacao) {
    this(
        imagens,
        mensagens,
        encontros,
        sessoes,
        limiteDeTaxa,
        limitesDeContaNova,
        processador,
        moderacao,
        armazem,
        canalDeEventos,
        geradorDeIds,
        relogio,
        transacao,
        _ -> new VerificacaoDeCsam.Resultado.Limpa(),
        ContaIndisponivel.semMotivoEspecifico(),
        (_, _, _) -> {});
  }

  ImagensDoEncontro(
      RepositorioDeImagensDoEncontro imagens,
      RepositorioDeMensagensDoEncontro mensagens,
      ConsultaDeEncontros encontros,
      Sessoes sessoes,
      LimiteDeTaxa limiteDeTaxa,
      LimitesDeContaNova limitesDeContaNova,
      ProcessadorDeImagem processador,
      ModeracaoDeImagem moderacao,
      ArmazemDeImagens armazem,
      CanalDeEventos canalDeEventos,
      GeradorDeIds geradorDeIds,
      Clock relogio,
      TransactionTemplate transacao,
      VerificacaoDeCsam verificacaoDeCsam,
      ContaIndisponivel contaIndisponivel,
      RespostaACsam respostaACsam) {
    this(
        imagens,
        mensagens,
        encontros,
        sessoes,
        limiteDeTaxa,
        limitesDeContaNova,
        processador,
        moderacao,
        armazem,
        canalDeEventos,
        geradorDeIds,
        relogio,
        transacao,
        verificacaoDeCsam,
        contaIndisponivel,
        supplierDireto(respostaACsam));
  }

  @Autowired
  ImagensDoEncontro(
      RepositorioDeImagensDoEncontro imagens,
      RepositorioDeMensagensDoEncontro mensagens,
      ConsultaDeEncontros encontros,
      Sessoes sessoes,
      LimiteDeTaxa limiteDeTaxa,
      LimitesDeContaNova limitesDeContaNova,
      ProcessadorDeImagem processador,
      ModeracaoDeImagem moderacao,
      ArmazemDeImagens armazem,
      CanalDeEventos canalDeEventos,
      GeradorDeIds geradorDeIds,
      Clock relogio,
      TransactionTemplate transacao,
      VerificacaoDeCsam verificacaoDeCsam,
      ContaIndisponivel contaIndisponivel,
      ObjectProvider<RespostaACsam> respostaACsam) {
    this(
        imagens,
        mensagens,
        encontros,
        sessoes,
        limiteDeTaxa,
        limitesDeContaNova,
        processador,
        moderacao,
        armazem,
        canalDeEventos,
        geradorDeIds,
        relogio,
        transacao,
        verificacaoDeCsam,
        contaIndisponivel,
        supplierDe(respostaACsam));
  }

  private ImagensDoEncontro(
      RepositorioDeImagensDoEncontro imagens,
      RepositorioDeMensagensDoEncontro mensagens,
      ConsultaDeEncontros encontros,
      Sessoes sessoes,
      LimiteDeTaxa limiteDeTaxa,
      LimitesDeContaNova limitesDeContaNova,
      ProcessadorDeImagem processador,
      ModeracaoDeImagem moderacao,
      ArmazemDeImagens armazem,
      CanalDeEventos canalDeEventos,
      GeradorDeIds geradorDeIds,
      Clock relogio,
      TransactionTemplate transacao,
      VerificacaoDeCsam verificacaoDeCsam,
      ContaIndisponivel contaIndisponivel,
      Supplier<RespostaACsam> respostaACsam) {
    this.imagens = imagens;
    this.mensagens = mensagens;
    this.encontros = encontros;
    this.sessoes = sessoes;
    this.limiteDeTaxa = limiteDeTaxa;
    this.limitesDeContaNova = limitesDeContaNova;
    this.processador = processador;
    this.moderacao = moderacao;
    this.verificacaoDeCsam = Objects.requireNonNull(verificacaoDeCsam);
    this.contaIndisponivel = Objects.requireNonNull(contaIndisponivel);
    this.respostaACsam = Objects.requireNonNull(respostaACsam);
    this.armazem = armazem;
    this.canalDeEventos = canalDeEventos;
    this.geradorDeIds = geradorDeIds;
    this.relogio = relogio;
    this.transacao = transacao;
    this.transacaoAParte =
        new TransactionTemplate(Objects.requireNonNull(transacao.getTransactionManager()));
    this.transacaoAParte.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
    this.transacaoAParte.setReadOnly(true);
  }

  private static Supplier<RespostaACsam> supplierDireto(RespostaACsam respostaACsam) {
    RespostaACsam validada = Objects.requireNonNull(respostaACsam, "respostaACsam");
    return () -> validada;
  }

  private static Supplier<RespostaACsam> supplierDe(ObjectProvider<RespostaACsam> provedor) {
    ObjectProvider<RespostaACsam> validado = Objects.requireNonNull(provedor, "respostaACsam");
    // Resolvido sob demanda para evitar ciclo na construção de singletons (CasosDeAbusoInfantil
    // -> ConteudoDenunciadoDoEncontro -> ImagensDoEncontro) e permitir boot isolado nos testes.
    return () ->
        validado
            .orderedStream()
            .findFirst()
            .orElseThrow(() ->
                new IllegalStateException(
                    "RespostaACsam indisponível para registrar correspondência CSAM"));
  }

  public MensagemVisao enviar(SessaoAtiva sessao, byte[] arquivo) {
    Objects.requireNonNull(sessao);
    Objects.requireNonNull(arquivo);
    exigirHabilitadasAntesDoProcessamento(sessao);
    limiteDeTaxa.consumir(REGRA_LIMITE, sessao.conta().valor().toString());
    try (ImagemProcessada processada = processador.processar(new ByteArrayInputStream(arquivo))) {
      switch (avaliarCsam(processada)) {
        case VerificacaoDeCsam.Resultado.Correspondencia(String classificacao) -> {
          respostaACsam.get().registrar(sessao.conta().valor(), processada, classificacao);
          throw contaIndisponivel.erro(sessao.conta(), EstadoConta.SUSPENSA);
        }
        case VerificacaoDeCsam.Resultado.Indisponivel _ ->
            throw new ErroDeNegocio(CodigoWeb.PROCESSAMENTO_INDISPONIVEL, MENSAGEM_INDISPONIVEL);
        case VerificacaoDeCsam.Resultado.Limpa _ -> {}
      }
      ModeracaoDeImagem.Veredito veredito = avaliarModeracao(processada);
      switch (veredito) {
        case SINALIZADA -> throw CodigoChat.IMAGEM_RECUSADA.erro();
        case INDISPONIVEL -> {
          if (moderacao.configurada()) {
            throw new ErroDeNegocio(CodigoWeb.PROCESSAMENTO_INDISPONIVEL, MENSAGEM_INDISPONIVEL);
          }
        }
        case LIBERADA -> {}
      }
      try {
        return Objects.requireNonNull(
            transacao.execute(status -> gravarNaTransacao(sessao, processada)));
      } catch (UncheckedIOException erro) {
        LOG.error("O armazém de imagens não guardou a imagem do encontro", erro);
        throw new ErroDeNegocio(CodigoWeb.PROCESSAMENTO_INDISPONIVEL, MENSAGEM_INDISPONIVEL);
      }
    }
  }

  private VerificacaoDeCsam.Resultado avaliarCsam(ImagemProcessada processada) {
    try {
      return verificacaoDeCsam.avaliar(processada.paraModeracao());
    } catch (RuntimeException erro) {
      LOG.warn(
          "Verificação CSAM falhou ao avaliar imagem do encontro ({})",
          erro.getClass().getSimpleName());
      return new VerificacaoDeCsam.Resultado.Indisponivel();
    }
  }

  private ModeracaoDeImagem.Veredito avaliarModeracao(ImagemProcessada processada) {
    try {
      return moderacao.avaliar(processada.paraModeracao());
    } catch (RuntimeException erro) {
      LOG.warn("Moderação automática falhou ao avaliar imagem do encontro", erro);
      return ModeracaoDeImagem.Veredito.INDISPONIVEL;
    }
  }

  public Optional<Resource> abrir(SessaoAtiva sessao, UUID imagemId, Variante variante) {
    Objects.requireNonNull(sessao);
    Objects.requireNonNull(imagemId);
    Objects.requireNonNull(variante);
    return transacao.execute(status -> {
      sessoes.conferir(sessao);
      SituacaoDoEncontro situacao = encontros.situacaoParaChat(sessao.conta());
      if (!(situacao instanceof SituacaoDoEncontro.EmAndamento andamento)) {
        return Optional.empty();
      }
      return imagens
          .porId(imagemId)
          .filter(img -> img.encontroId().equals(andamento.encontroId()))
          .filter(img -> !imagens.estaOcultaPara(imagemId, sessao.conta()))
          .flatMap(img -> armazem.ler(CATEGORIA, img.id(), variante));
    });
  }

  public void ocultarPara(UUID imagemId, ContaId conta) {
    Objects.requireNonNull(imagemId);
    Objects.requireNonNull(conta);
    transacao.executeWithoutResult(status -> imagens.ocultarPara(imagemId, conta));
  }

  /** Apaga o registro da imagem no encontro e remove os arquivos após o commit da transação. */
  public void apagar(UUID imagemId) {
    Objects.requireNonNull(imagemId);
    if (TransactionSynchronizationManager.isActualTransactionActive()) {
      imagens.apagarPorId(imagemId);
      if (TransactionSynchronizationManager.isSynchronizationActive()) {
        TransactionSynchronizationManager.registerSynchronization(
            new TransactionSynchronization() {
              @Override
              public void afterCommit() {
                armazem.apagar(CATEGORIA, imagemId);
              }
            });
      }
    } else {
      transacao.executeWithoutResult(_ -> imagens.apagarPorId(imagemId));
      armazem.apagar(CATEGORIA, imagemId);
    }
  }

  private void exigirHabilitadasAntesDoProcessamento(SessaoAtiva sessao) {
    transacao.executeWithoutResult(status -> {
      sessoes.conferir(sessao);
      exigirComImagensHabilitadas(sessao.conta());
    });
  }

  private MensagemVisao gravarNaTransacao(SessaoAtiva sessao, ImagemProcessada processada) {
    sessoes.conferir(sessao);
    SituacaoDoEncontro.EmAndamento andamento =
        exigirComImagensHabilitadas(encontros.situacaoParaChatEmEscrita(sessao.conta()));
    limitesDeContaNova.consumir(sessao.conta(), TipoDeLimiteNovo.IMAGEM);

    Instant agora = relogio.instant();
    UUID imagemId = geradorDeIds.novo();
    UUID mensagemId = geradorDeIds.novo();

    ImagemDoEncontro salvaImagem =
        imagens.gravar(
            new ImagemDoEncontro(
                imagemId,
                andamento.encontroId(),
                sessao.conta(),
                processada.largura(),
                processada.altura(),
                agora));
    MensagemDoEncontro salvaMensagem =
        mensagens.gravarImagem(mensagemId, andamento.encontroId(), sessao.conta(), imagemId, agora);

    TransactionSynchronizationManager.registerSynchronization(new ArquivosAoTerminar(imagemId));
    armazem.guardar(CATEGORIA, imagemId, processada);

    List<Envio> envios =
        andamento.participantes().stream()
            .map(destinatario ->
                new Envio(
                    destinatario,
                    new Evento(
                        ChatDoEncontro.EVENTO_MENSAGEM,
                        MensagemVisao.de(salvaMensagem, destinatario, salvaImagem))))
            .toList();
    canalDeEventos.publicar(envios);
    return MensagemVisao.de(salvaMensagem, sessao.conta(), salvaImagem);
  }

  private SituacaoDoEncontro.EmAndamento exigirComImagensHabilitadas(ContaId conta) {
    return exigirComImagensHabilitadas(encontros.situacaoParaChat(conta));
  }

  private SituacaoDoEncontro.EmAndamento exigirComImagensHabilitadas(SituacaoDoEncontro situacao) {
    SituacaoDoEncontro.EmAndamento andamento =
        switch (situacao) {
          case SituacaoDoEncontro.EmAndamento ativo -> ativo;
          case SituacaoDoEncontro.SemChat _ -> throw CodigoChat.ENCONTRO_SEM_CHAT.erro();
          case SituacaoDoEncontro.ForaDeEncontro _ -> throw CodigoEncontro.FORA_DE_ENCONTRO.erro();
        };
    if (!andamento.imagensHabilitadas()) {
      throw CodigoChat.IMAGENS_DESLIGADAS.erro();
    }
    return andamento;
  }

  private final class ArquivosAoTerminar implements TransactionSynchronization {

    private final UUID imagemId;

    ArquivosAoTerminar(UUID imagemId) {
      this.imagemId = imagemId;
    }

    @Override
    public void afterCompletion(int status) {
      switch (status) {
        case STATUS_COMMITTED -> {}
        case STATUS_ROLLED_BACK -> armazem.apagar(CATEGORIA, imagemId);
        default -> apagarSeNaoGravada();
      }
    }

    private void apagarSeNaoGravada() {
      boolean confirmada;
      try {
        confirmada =
            Boolean.TRUE.equals(transacaoAParte.execute(_ -> imagens.porId(imagemId).isPresent()));
      } catch (RuntimeException erro) {
        LOG.warn("Desfecho desconhecido ao guardar imagem do encontro {}", imagemId, erro);
        return;
      }
      if (!confirmada) {
        armazem.apagar(CATEGORIA, imagemId);
      }
    }
  }
}
