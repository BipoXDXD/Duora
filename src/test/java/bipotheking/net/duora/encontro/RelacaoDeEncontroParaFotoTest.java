package bipotheking.net.duora.encontro;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import bipotheking.net.duora.conta.ContaId;
import bipotheking.net.duora.encontro.RetratoGravado.ParticipanteGravado;
import bipotheking.net.duora.encontro.dominio.FaseDoEncontro;
import bipotheking.net.duora.encontro.dominio.FaseDoEncontro.EmAndamento;
import bipotheking.net.duora.encontro.dominio.FaseDoEncontro.Encerrado;
import bipotheking.net.duora.encontro.dominio.MotivoEncerramento;
import bipotheking.net.duora.game.Assento;
import bipotheking.net.duora.game.CatalogoDeCenarios;
import bipotheking.net.duora.game.Composicao;
import bipotheking.net.duora.game.Estado;
import bipotheking.net.duora.game.Fase;
import bipotheking.net.duora.game.Terraco;
import bipotheking.net.duora.nucleo.GeradorDeIds;
import bipotheking.net.duora.web.RelogioDeTeste;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicBoolean;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.context.ApplicationEventPublisher;

class RelacaoDeEncontroParaFotoTest {
  private static final Instant INICIO = Instant.parse("2026-12-01T12:00:00Z");
  private final ContaId ana = new ContaId(UUID.fromString("00000000-0000-4000-8000-000000000001"));
  private final ContaId bia = new ContaId(UUID.fromString("00000000-0000-4000-8000-000000000002"));
  private final RelogioDeTeste relogio = new RelogioDeTeste(INICIO.plusSeconds(60));

  @Test
  void exigeContasDistintasExperimentoLigadoEncontroAtivoConsentimentoEMarco() {
    RepositorioDeEncontros repo = mock(RepositorioDeEncontros.class);
    AtomicBoolean ativo = new AtomicBoolean(true);
    var relacao = new RelacaoDeEncontroParaFoto(repo, relogio::instant, ativo::get);

    // Mesma conta nunca ativa.
    assertThat(relacao.revelacaoGradualAtivaEntre(ana, ana)).isFalse();

    // Sem encontro ativo.
    when(repo.ativoEntre(ana, bia)).thenReturn(Optional.empty());
    assertThat(relacao.revelacaoGradualAtivaEntre(ana, bia)).isFalse();

    // Sem consentimento mútuo.
    when(repo.ativoEntre(ana, bia))
        .thenReturn(
            Optional.of(
                gravado(
                    Set.of(Assento.A),
                    composicaoComAmbos(),
                    Optional.of(new EmAndamento(INICIO, Optional.empty())),
                    Optional.empty())));
    assertThat(relacao.revelacaoGradualAtivaEntre(ana, bia)).isFalse();

    // Consentimento mútuo mas sem marco (só A colocou peça).
    when(repo.ativoEntre(ana, bia))
        .thenReturn(
            Optional.of(
                gravado(
                    Set.of(Assento.A, Assento.B),
                    new Composicao(Map.of(Terraco.TELESCOPIO, Terraco.C1)),
                    Optional.of(new EmAndamento(INICIO, Optional.empty())),
                    Optional.empty())));
    assertThat(relacao.revelacaoGradualAtivaEntre(ana, bia)).isFalse();

    // Encerrado no retrato ou no SQL não ativa.
    when(repo.ativoEntre(ana, bia))
        .thenReturn(
            Optional.of(
                gravado(
                    Set.of(Assento.A, Assento.B),
                    composicaoComAmbos(),
                    Optional.of(
                        new Encerrado(
                            MotivoEncerramento.SAIU,
                            INICIO.plusSeconds(30),
                            Optional.of(Assento.A))),
                    Optional.empty())));
    assertThat(relacao.revelacaoGradualAtivaEntre(ana, bia)).isFalse();

    when(repo.ativoEntre(ana, bia))
        .thenReturn(
            Optional.of(
                gravado(
                    Set.of(Assento.A, Assento.B),
                    composicaoComAmbos(),
                    Optional.of(new EmAndamento(INICIO, Optional.empty())),
                    Optional.of(INICIO.plusSeconds(30)))));
    assertThat(relacao.revelacaoGradualAtivaEntre(ana, bia)).isFalse();

    // Completo: experimento + ativo + consentimento mútuo + marco.
    when(repo.ativoEntre(ana, bia))
        .thenReturn(
            Optional.of(
                gravado(
                    Set.of(Assento.A, Assento.B),
                    composicaoComAmbos(),
                    Optional.of(new EmAndamento(INICIO, Optional.empty())),
                    Optional.empty())));
    assertThat(relacao.revelacaoGradualAtivaEntre(ana, bia)).isTrue();

    // Experimento desligado desativa imediatamente.
    ativo.set(false);
    assertThat(relacao.revelacaoGradualAtivaEntre(ana, bia)).isFalse();

    // Encontro vencido pelo relógio (30 min) não libera mesmo antes da varredura.
    ativo.set(true);
    relogio.avancar(Duration.ofMinutes(29));
    assertThat(relacao.revelacaoGradualAtivaEntre(ana, bia)).isFalse();
  }

  @Test
  void respeitaLimitesDoEncontroCustomizadoAoVerificarPrazo() {
    RepositorioDeEncontros repo = mock(RepositorioDeEncontros.class);
    when(repo.ativoEntre(ana, bia))
        .thenReturn(
            Optional.of(
                gravado(
                    Set.of(Assento.A, Assento.B),
                    composicaoComAmbos(),
                    Optional.of(new EmAndamento(INICIO, Optional.empty())),
                    Optional.empty())));
    LimitesDoEncontro limitesCurtos =
        new LimitesDoEncontro(
            Duration.ofMinutes(5),
            LimitesDoEncontro.PADRAO.aviso(),
            LimitesDoEncontro.PADRAO.conviteSemConvidado(),
            LimitesDoEncontro.PADRAO.pedidoDeEncerrar(),
            LimitesDoEncontro.PADRAO.presenca(),
            LimitesDoEncontro.PADRAO.lapide());
    var relacaoCurta =
        new RelacaoDeEncontroParaFoto(repo, relogio::instant, () -> true, limitesCurtos);

    // Em INICIO + 60s ainda está dentro do prazo curto de 5 minutos.
    assertThat(relacaoCurta.revelacaoGradualAtivaEntre(ana, bia)).isTrue();

    // Avança para INICIO + 5 min: antes de LimitesDoEncontro.PADRAO (30 min), mas vencido no limite
    // customizado.
    relogio.avancar(Duration.ofMinutes(4));
    assertThat(relacaoCurta.revelacaoGradualAtivaEntre(ana, bia)).isFalse();
  }

  @Test
  void consultaEstadoPersistidoEmWriteThroughEntreInstancias() {
    FixtureDeSalas.Ambiente base = FixtureDeSalas.ambiente(relogio, LimitesSala.PADRAO);
    @SuppressWarnings("unchecked")
    ObjectProvider<ExperimentoDeRevelacaoFoto> provedor = mock(ObjectProvider.class);
    when(provedor.getIfAvailable(any())).thenReturn(() -> true);
    @SuppressWarnings("unchecked")
    ObjectProvider<bipotheking.net.duora.eventos.CanalDeEventos> canal = mock(ObjectProvider.class);
    Encontros instanciaA =
        new Encontros(
            base.repositorio(),
            base.encontros(),
            relogio::instant,
            LimitesSala.PADRAO,
            LimitesDoEncontro.PADRAO,
            new CatalogoDeCenarios(List.of(Terraco.CENARIO)),
            base.transacao(),
            new GeradorDeIds(relogio, new SecureRandom()),
            canal,
            mock(ApplicationEventPublisher.class),
            provedor);
    RelacaoDeEncontroParaFoto instanciaB =
        new RelacaoDeEncontroParaFoto(base.encontros(), relogio::instant, () -> true);

    instanciaA.criarPareada(ana, Apelido.de("Ana"), bia, Apelido.de("Bia"), Terraco.CENARIO);
    instanciaA.consultar(ana).orElseThrow();
    instanciaA.consultar(bia).orElseThrow();
    instanciaA.tocarAbertura(ana);
    long versao = instanciaA.tocarAbertura(bia).versao();

    instanciaA.consentirRevelacaoFoto(ana, true);
    instanciaA.consentirRevelacaoFoto(bia, true);
    instanciaA.colocar(ana, Terraco.TELESCOPIO.id(), Terraco.C1.id(), versao);
    assertThat(instanciaB.revelacaoGradualAtivaEntre(ana, bia)).isFalse();

    instanciaA.colocar(bia, Terraco.BANCO.id(), Terraco.C2.id(), versao + 1);
    assertThat(instanciaB.revelacaoGradualAtivaEntre(ana, bia)).isTrue();
    assertThat(instanciaB.revelacaoGradualAtivaEntre(bia, ana)).isTrue();

    instanciaA.consentirRevelacaoFoto(ana, false);
    assertThat(instanciaB.revelacaoGradualAtivaEntre(ana, bia)).isFalse();
    assertThat(instanciaB.revelacaoGradualAtivaEntre(bia, ana)).isFalse();
  }

  private EncontroGravado gravado(
      Set<Assento> consentimentoRevelacao,
      Composicao composicao,
      Optional<FaseDoEncontro> faseNativa,
      Optional<Instant> encerradoEm) {
    Estado jogo = new Estado(new Fase.Montando(), 2, composicao, Set.of(), Optional.empty());
    RetratoGravado retrato =
        new RetratoGravado(
            "EM_ANDAMENTO",
            jogo,
            Map.of(
                Assento.A,
                new ParticipanteGravado(Assento.A, ana, "Ana", Optional.empty()),
                Assento.B,
                new ParticipanteGravado(Assento.B, bia, "Bia", Optional.empty())),
            Optional.empty(),
            Set.of(),
            faseNativa,
            false,
            consentimentoRevelacao);
    return new EncontroGravado(
        UUID.randomUUID().toString(),
        RepositorioDeEncontros.Origem.PUBLICO,
        Terraco.ID,
        Optional.empty(),
        0,
        retrato,
        INICIO,
        Optional.of(INICIO.plus(Duration.ofMinutes(30))),
        encerradoEm,
        encerradoEm.map(_ -> "SAIU"));
  }

  private static Composicao composicaoComAmbos() {
    return new Composicao(Map.of(Terraco.TELESCOPIO, Terraco.C1, Terraco.BANCO, Terraco.C2));
  }
}
