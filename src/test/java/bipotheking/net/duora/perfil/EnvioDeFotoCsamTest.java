package bipotheking.net.duora.perfil;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import bipotheking.net.duora.conta.CodigoSessao;
import bipotheking.net.duora.conta.ConsultaDeContas;
import bipotheking.net.duora.conta.ContaId;
import bipotheking.net.duora.conta.ContaIndisponivel;
import bipotheking.net.duora.conta.ContasDeTeste;
import bipotheking.net.duora.csam.RespostaACsam;
import bipotheking.net.duora.csam.VerificacaoDeCsam;
import bipotheking.net.duora.csam.VerificacaoDeCsam.Resultado;
import bipotheking.net.duora.nucleo.ErroDeNegocio;
import bipotheking.net.duora.nucleo.GeradorDeIds;
import bipotheking.net.duora.nucleo.TipoDeErro;
import bipotheking.net.duora.perfil.dominio.EstadoDaFoto;
import bipotheking.net.duora.perfil.dominio.FotoDePerfil;
import bipotheking.net.duora.perfil.dominio.RepositorioDeFotos;
import bipotheking.net.duora.web.ArmazemDeImagens;
import bipotheking.net.duora.web.BancoDeTeste;
import bipotheking.net.duora.web.CodigoWeb;
import bipotheking.net.duora.web.Idempotencia;
import bipotheking.net.duora.web.ImagemProcessada;
import bipotheking.net.duora.web.LimiteDeTaxa;
import bipotheking.net.duora.web.ModeracaoDeImagem;
import bipotheking.net.duora.web.ModeracaoDeImagem.Veredito;
import bipotheking.net.duora.web.ProcessadorDeImagem;
import bipotheking.net.duora.web.Variante;
import io.micrometer.core.instrument.MeterRegistry;
import java.nio.file.Files;
import java.time.Clock;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.transaction.support.TransactionTemplate;

/** Integração da verificação de CSAM antes da moderação visual e da gravação em fotos de perfil. */
class EnvioDeFotoCsamTest extends BancoDeTeste {

  @Autowired private FotosDeTeste fotosDeTeste;
  @Autowired private ContasDeTeste contas;
  @Autowired private RepositorioDeFotos repositorio;
  @Autowired private ArmazemDeImagens armazem;
  @Autowired private ConsultaDeContas consultaDeContas;
  @Autowired private ProcessadorDeImagem processador;
  @Autowired private LimiteDeTaxa limiteDeTaxa;
  @Autowired private Idempotencia idempotencia;
  @Autowired private GeradorDeIds geradorDeIds;
  @Autowired private TransactionTemplate transacao;
  @Autowired private Clock relogioDoSistema;
  @Autowired private AcessoAFoto acesso;
  @Autowired private MeterRegistry metricas;

  private final byte[] retrato = FotosDeTeste.fixture(FotosDeTeste.RETRATO);

  @Test
  void correspondenciaCsamBloqueiaSemRekognitionRegistraAbusoELiberaChave() {
    ContaId conta = contas.criarAtiva().id();
    FotoId aprovadaAntes = fotosDeTeste.enviarAprovada(conta);
    ModeracaoDeImagem moderacao = mock(ModeracaoDeImagem.class);
    AtomicReference<ImagemProcessada> imagemRegistrada = new AtomicReference<>();
    RespostaACsam respostaACsam =
        (contaSuspeitaId, imagem, classificacao) -> {
          assertThat(contaSuspeitaId).isEqualTo(conta.valor());
          assertThat(classificacao).isEqualTo("csam");
          imagemRegistrada.set(imagem);
        };
    FotosDoPerfil servico =
        fotosCom(_ -> new Resultado.Correspondencia("csam"), moderacao, respostaACsam);

    assertThatThrownBy(() -> servico.enviar(conta, retrato, "chave-csam-0001"))
        .isInstanceOfSatisfying(
            ErroDeNegocio.class,
            erro -> {
              assertThat(erro.codigo()).isEqualTo(CodigoSessao.CONTA_INDISPONIVEL);
              assertThat(erro.codigo().tipo()).isEqualTo(TipoDeErro.PROIBIDO);
              assertThat(erro.extras()).containsEntry("situacao", "SUSPENSA");
              assertThat(String.valueOf(erro.extras().get("motivo")))
                  .doesNotContainIgnoringCase("csam");
            });

    verifyNoInteractions(moderacao);
    ImagemProcessada capturada = imagemRegistrada.get();
    assertThat(capturada).isNotNull();
    assertThat(Files.exists(capturada.nitida())).isFalse();
    assertThat(Files.exists(capturada.borrada())).isFalse();
    assertThat(Files.exists(capturada.paraModeracao())).isFalse();

    assertThat(repositorio.daConta(conta))
        .extracting(FotoDePerfil::id)
        .containsExactly(aprovadaAntes);
    assertThat(armazem.ler(FotosDoPerfil.CATEGORIA, aprovadaAntes.valor(), Variante.NITIDA))
        .isPresent();
    assertThat(contarChaveIdempotencia(conta, "chave-csam-0001")).isZero();
  }

  @Test
  void csamIndisponivelFalhaFechadoCom503SemChamarRekognition() {
    ContaId conta = contas.criarAtiva().id();
    ModeracaoDeImagem moderacao = mock(ModeracaoDeImagem.class);
    RespostaACsam respostaACsam = mock(RespostaACsam.class);
    VerificacaoDeCsam verificacao = mock(VerificacaoDeCsam.class);
    when(verificacao.avaliar(any())).thenReturn(new Resultado.Indisponivel());
    FotosDoPerfil servico = fotosCom(verificacao, moderacao, respostaACsam);

    assertThatThrownBy(() -> servico.enviar(conta, retrato, "chave-csam-indisponivel-01"))
        .isInstanceOfSatisfying(
            ErroDeNegocio.class,
            erro -> {
              assertThat(erro.codigo()).isEqualTo(CodigoWeb.PROCESSAMENTO_INDISPONIVEL);
              assertThat(erro.codigo().tipo()).isEqualTo(TipoDeErro.INDISPONIVEL);
            });

    verifyNoInteractions(moderacao);
    verifyNoInteractions(respostaACsam);
    assertThat(repositorio.daConta(conta)).isEmpty();
    assertThat(contarChaveIdempotencia(conta, "chave-csam-indisponivel-01")).isZero();

    when(verificacao.avaliar(any())).thenReturn(new Resultado.Limpa());
    when(moderacao.avaliar(any())).thenReturn(Veredito.INDISPONIVEL);
    FotoEnviada reenvio = servico.enviar(conta, retrato, "chave-csam-indisponivel-01");
    assertThat(reenvio.estado()).isEqualTo(EstadoDaFoto.PENDENTE);
  }

  @Test
  void csamQueLancaExcecaoFalhaFechadoCom503SemChamarRekognition() {
    ContaId conta = contas.criarAtiva().id();
    ModeracaoDeImagem moderacao = mock(ModeracaoDeImagem.class);
    RespostaACsam respostaACsam = mock(RespostaACsam.class);
    VerificacaoDeCsam quebrada =
        _ -> {
          throw new IllegalStateException("falha inesperada");
        };
    FotosDoPerfil servico = fotosCom(quebrada, moderacao, respostaACsam);

    assertThatThrownBy(() -> servico.enviar(conta, retrato, null))
        .isInstanceOfSatisfying(
            ErroDeNegocio.class,
            erro -> {
              assertThat(erro.codigo()).isEqualTo(CodigoWeb.PROCESSAMENTO_INDISPONIVEL);
              assertThat(erro.codigo().tipo()).isEqualTo(TipoDeErro.INDISPONIVEL);
            });

    verifyNoInteractions(moderacao);
    verifyNoInteractions(respostaACsam);
    assertThat(repositorio.daConta(conta)).isEmpty();
  }

  @Test
  void csamLimpaSegueParaModeracaoVisualEAprova() {
    ContaId conta = contas.criarAtiva().id();
    ModeracaoDeImagem moderacao = mock(ModeracaoDeImagem.class);
    when(moderacao.avaliar(any())).thenReturn(Veredito.LIBERADA);
    RespostaACsam respostaACsam = mock(RespostaACsam.class);
    FotosDoPerfil servico = fotosCom(_ -> new Resultado.Limpa(), moderacao, respostaACsam);

    FotoEnviada enviada = servico.enviar(conta, retrato, null);

    assertThat(enviada.estado()).isEqualTo(EstadoDaFoto.APROVADA);
    verify(moderacao).avaliar(any());
    verifyNoInteractions(respostaACsam);
  }

  @Test
  void falhaAoPreservarEvidenciaAindaSuspendeContaEmContingencia() {
    ContaId conta = contas.criarAtiva().id();
    ModeracaoDeImagem moderacao = mock(ModeracaoDeImagem.class);
    RespostaACsam respostaACsam = mock(RespostaACsam.class);
    org.mockito.Mockito.doThrow(new IllegalStateException("disco cheio"))
        .when(respostaACsam)
        .registrar(any(), any(), any());
    FotosDoPerfil servico =
        fotosCom(_ -> new Resultado.Correspondencia("csam"), moderacao, respostaACsam);

    assertThatThrownBy(() -> servico.enviar(conta, retrato, null))
        .isInstanceOfSatisfying(
            ErroDeNegocio.class,
            erro -> assertThat(erro.codigo()).isEqualTo(CodigoSessao.CONTA_INDISPONIVEL));

    verify(respostaACsam).suspenderPorFalha(conta.valor());
    verifyNoInteractions(moderacao);
  }

  private FotosDoPerfil fotosCom(
      VerificacaoDeCsam verificacaoDeCsam,
      ModeracaoDeImagem moderacao,
      RespostaACsam respostaACsam) {
    TriagemDeFoto triagem = new TriagemDeFoto(processador, moderacao, verificacaoDeCsam, metricas);
    EnvioDeFoto envio =
        new EnvioDeFoto(
            repositorio,
            consultaDeContas,
            triagem,
            armazem,
            geradorDeIds,
            transacao,
            relogioDoSistema,
            ContaIndisponivel.semMotivoEspecifico(),
            respostaACsam);
    return new FotosDoPerfil(
        repositorio, armazem, transacao, acesso, limiteDeTaxa, idempotencia, envio);
  }

  private long contarChaveIdempotencia(ContaId conta, String chave) {
    return jdbc.sql(
            "select count(*) from chave_de_idempotencia where escopo = :escopo and chave = :chave")
        .param("escopo", "foto:" + conta)
        .param("chave", chave)
        .query(Long.class)
        .single();
  }
}
