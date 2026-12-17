package bipotheking.net.duora.encontro;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import bipotheking.net.duora.conta.ContaId;
import bipotheking.net.duora.conta.EstadoConta;
import bipotheking.net.duora.conta.SessaoAtiva;
import bipotheking.net.duora.conta.Sessoes;
import bipotheking.net.duora.encontro.RetratoGravado.ParticipanteGravado;
import bipotheking.net.duora.encontro.dominio.FaseDoEncontro.EmAndamento;
import bipotheking.net.duora.eventos.CanalDeEventos;
import bipotheking.net.duora.eventos.Envio;
import bipotheking.net.duora.game.Assento;
import bipotheking.net.duora.game.CatalogoDeCenarios;
import bipotheking.net.duora.game.Composicao;
import bipotheking.net.duora.game.Estado;
import bipotheking.net.duora.game.Fase;
import bipotheking.net.duora.game.Terraco;
import bipotheking.net.duora.nucleo.ErroDeNegocio;
import bipotheking.net.duora.nucleo.GeradorDeIds;
import bipotheking.net.duora.perfil.FotoId;
import bipotheking.net.duora.perfil.UrlDaFoto;
import bipotheking.net.duora.web.CodigoWeb;
import bipotheking.net.duora.web.Idempotencia;
import bipotheking.net.duora.web.RelogioDeTeste;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.context.ApplicationEventPublisher;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

class EncontroRevelacaoFotoTest {
  private final RelogioDeTeste relogio = new RelogioDeTeste(Instant.parse("2026-12-01T12:00:00Z"));
  private final ContaId ana = new ContaId(UUID.fromString("00000000-0000-4000-8000-000000000001"));
  private final ContaId bia = new ContaId(UUID.fromString("00000000-0000-4000-8000-000000000002"));
  private final FotoId fotoAna =
      new FotoId(UUID.fromString("00000000-0000-4000-8000-000000000011"));
  private final FotoId fotoBia =
      new FotoId(UUID.fromString("00000000-0000-4000-8000-000000000012"));
  private final JsonMapper json = JsonMapper.builder().build();

  @Test
  void terracoAnonimoOmiteRevelacaoFotoEFotoSuaveNoJson() {
    var ambiente = criarAmbiente(() -> true);
    Encontros.Entrada entrada = ambiente.salas().criar(Apelido.de("Ana"), Terraco.CENARIO);
    Visao visao = ambiente.salas().entrar(entrada.visao().convite(), Apelido.de("Bia")).visao();

    assertThat(visao.revelacaoFoto()).isNull();
    assertThat(visao.parceiro()).isNotNull();
    assertThat(visao.parceiro().fotoSuaveUrl()).isNull();

    JsonNode jsonVisao = json.readTree(json.writeValueAsString(visao));
    assertThat(jsonVisao.has("revelacaoFoto")).isFalse();
    assertThat(jsonVisao.get("parceiro").has("fotoSuaveUrl")).isFalse();
  }

  @Test
  void experimentoDesligadoRecusaAceitePermiteRevogacaoEOcultaFotoSuave() {
    AtomicBoolean ativo = new AtomicBoolean(true);
    var ambiente = criarAmbiente(ativo::get);
    String encontroId = abrirComFotos(ambiente.salas(), Optional.of(fotoAna), Optional.of(fotoBia));

    ambiente.salas().consentirRevelacaoFoto(ana, true);
    ambiente.salas().consentirRevelacaoFoto(bia, true);
    long versao = ambiente.salas().consultar(ana).orElseThrow().versao();
    ambiente.salas().colocar(ana, Terraco.TELESCOPIO.id(), Terraco.C1.id(), versao);
    Visao comMarco = ambiente.salas().colocar(bia, Terraco.BANCO.id(), Terraco.C2.id(), versao + 1);
    assertThat(comMarco.revelacaoFoto())
        .isEqualTo(new Visao.VisaoRevelacaoFoto(true, true, true, true, true));
    assertThat(comMarco.parceiro().fotoSuaveUrl()).isEqualTo(UrlDaFoto.suave(fotoAna));

    // Desligar o experimento rebaixa imediatamente na leitura seguinte sem apagar a borrada.
    ativo.set(false);
    Visao desligado = ambiente.salas().consultar(bia).orElseThrow();
    assertThat(desligado.revelacaoFoto())
        .isEqualTo(new Visao.VisaoRevelacaoFoto(false, true, true, false, true));
    assertThat(desligado.parceiro().fotoSuaveUrl()).isNull();
    assertThat(desligado.parceiro().fotoBorradaUrl()).isEqualTo(UrlDaFoto.borrada(fotoAna));

    // Novo aceite é recusado com conflito; revogação segue permitida e persiste write-through.
    assertThatThrownBy(() -> ambiente.salas().consentirRevelacaoFoto(ana, true))
        .isInstanceOfSatisfying(
            ErroDeNegocio.class,
            erro -> assertThat(erro.codigo()).isEqualTo(CodigoEncontro.ACAO_DE_ENCONTRO_INVALIDA));

    Visao revogado = ambiente.salas().consentirRevelacaoFoto(ana, false);
    assertThat(revogado.revelacaoFoto())
        .isEqualTo(new Visao.VisaoRevelacaoFoto(false, false, true, false, true));
    assertThat(
            ambiente
                .encontros()
                .porId(encontroId)
                .orElseThrow()
                .retrato()
                .consentimentoDeRevelacaoFoto())
        .containsExactly(Assento.B);

    // Revogação idempotente quando já ausente.
    Visao revogadoDeNovo = ambiente.salas().consentirRevelacaoFoto(ana, false);
    assertThat(revogadoDeNovo.revelacaoFoto().voce()).isFalse();
  }

  @Test
  void consentimentoEMarcoLiberamFotoSuaveWriteThroughENotificamParceiro() {
    var ambiente = criarAmbiente(() -> true);
    String encontroId =
        ambiente
            .salas()
            .criarPareada(
                ana,
                Apelido.de("Ana"),
                new Cartao(Optional.of(fotoAna), Optional.empty()),
                bia,
                Apelido.de("Bia"),
                new Cartao(Optional.of(fotoBia), Optional.empty()),
                Terraco.CENARIO);

    // Antes de ambos entrarem (AguardandoPresenca), consentir é inválido.
    ambiente.salas().consultar(ana).orElseThrow();
    assertThatThrownBy(() -> ambiente.salas().consentirRevelacaoFoto(ana, true))
        .isInstanceOfSatisfying(
            ErroDeNegocio.class,
            erro -> assertThat(erro.codigo()).isEqualTo(CodigoEncontro.ACAO_DE_ENCONTRO_INVALIDA));

    // Entra Bia -> EmAndamento.
    Visao inicioBia = ambiente.salas().consultar(bia).orElseThrow();
    assertThat(inicioBia.revelacaoFoto())
        .isEqualTo(new Visao.VisaoRevelacaoFoto(true, false, false, false, false));
    assertThat(inicioBia.parceiro().fotoSuaveUrl()).isNull();
    ambiente.salas().tocarAbertura(ana);
    long versao = ambiente.salas().tocarAbertura(bia).versao();

    // Corpo nulo falha validação.
    assertThatThrownBy(() -> ambiente.salas().consentirRevelacaoFoto(ana, null))
        .isInstanceOfSatisfying(
            ErroDeNegocio.class,
            erro -> assertThat(erro.codigo()).isEqualTo(CodigoWeb.CORPO_INVALIDO));

    ambiente.envios().clear();
    Visao aConsentiu = ambiente.salas().consentirRevelacaoFoto(ana, true);
    assertThat(aConsentiu.revelacaoFoto())
        .isEqualTo(new Visao.VisaoRevelacaoFoto(true, true, false, false, false));
    assertThat(aConsentiu.parceiro().fotoSuaveUrl()).isNull();
    assertThat(
            ambiente
                .encontros()
                .porId(encontroId)
                .orElseThrow()
                .retrato()
                .consentimentoDeRevelacaoFoto())
        .containsExactly(Assento.A);
    assertThat(ultimoEstadoPara(ambiente.envios(), bia).revelacaoFoto())
        .isEqualTo(new Visao.VisaoRevelacaoFoto(true, false, true, false, false));

    ambiente.envios().clear();
    Visao bConsentiu = ambiente.salas().consentirRevelacaoFoto(bia, true);
    assertThat(bConsentiu.revelacaoFoto())
        .isEqualTo(new Visao.VisaoRevelacaoFoto(true, true, true, true, false));
    assertThat(bConsentiu.parceiro().fotoSuaveUrl()).isNull();
    assertThat(
            ambiente
                .encontros()
                .porId(encontroId)
                .orElseThrow()
                .retrato()
                .consentimentoDeRevelacaoFoto())
        .containsExactlyInAnyOrder(Assento.A, Assento.B);

    // Só A coloca peça: marco ainda não atingido.
    Visao soA = ambiente.salas().colocar(ana, Terraco.TELESCOPIO.id(), Terraco.C1.id(), versao);
    assertThat(soA.revelacaoFoto())
        .isEqualTo(new Visao.VisaoRevelacaoFoto(true, true, true, true, false));
    assertThat(soA.parceiro().fotoSuaveUrl()).isNull();

    // B coloca a 1ª peça: marco atingido, ambos recebem fotoSuaveUrl mantendo fotoBorradaUrl.
    ambiente.envios().clear();
    Visao ambosPecas =
        ambiente.salas().colocar(bia, Terraco.BANCO.id(), Terraco.C2.id(), soA.versao());
    assertThat(ambosPecas.revelacaoFoto())
        .isEqualTo(new Visao.VisaoRevelacaoFoto(true, true, true, true, true));
    assertThat(ambosPecas.parceiro().fotoSuaveUrl()).isEqualTo(UrlDaFoto.suave(fotoAna));
    assertThat(ambosPecas.parceiro().fotoBorradaUrl()).isEqualTo(UrlDaFoto.borrada(fotoAna));

    Visao estadoNotificadoParaAna = ultimoEstadoPara(ambiente.envios(), ana);
    assertThat(estadoNotificadoParaAna.revelacaoFoto())
        .isEqualTo(new Visao.VisaoRevelacaoFoto(true, true, true, true, true));
    assertThat(estadoNotificadoParaAna.parceiro().fotoSuaveUrl())
        .isEqualTo(UrlDaFoto.suave(fotoBia));
    assertThat(estadoNotificadoParaAna.parceiro().fotoBorradaUrl())
        .isEqualTo(UrlDaFoto.borrada(fotoBia));

    // Revogação por A derruba fotoSuaveUrl imediatamente e notifica B.
    ambiente.envios().clear();
    Visao aposRevogar = ambiente.salas().consentirRevelacaoFoto(ana, false);
    assertThat(aposRevogar.revelacaoFoto())
        .isEqualTo(new Visao.VisaoRevelacaoFoto(true, false, true, false, true));
    assertThat(aposRevogar.parceiro().fotoSuaveUrl()).isNull();
    Visao estadoB = ultimoEstadoPara(ambiente.envios(), bia);
    assertThat(estadoB.revelacaoFoto().ativa()).isFalse();
    assertThat(estadoB.parceiro().fotoSuaveUrl()).isNull();
  }

  @Test
  void parceiroSemFotoEleitaNaoRecebeFotoSuaveUrl() {
    var ambiente = criarAmbiente(() -> true);
    abrirComFotos(ambiente.salas(), Optional.empty(), Optional.of(fotoBia));

    ambiente.salas().consentirRevelacaoFoto(ana, true);
    ambiente.salas().consentirRevelacaoFoto(bia, true);
    long versao = ambiente.salas().consultar(ana).orElseThrow().versao();
    ambiente.salas().colocar(ana, Terraco.TELESCOPIO.id(), Terraco.C1.id(), versao);
    Visao visaoBia = ambiente.salas().colocar(bia, Terraco.BANCO.id(), Terraco.C2.id(), versao + 1);

    assertThat(visaoBia.revelacaoFoto().ativa()).isTrue();
    assertThat(visaoBia.revelacaoFoto().marcoAtingido()).isTrue();
    assertThat(visaoBia.parceiro().fotoBorradaUrl()).isNull();
    assertThat(visaoBia.parceiro().fotoSuaveUrl()).isNull();

    Visao visaoAna = ambiente.salas().consultar(ana).orElseThrow();
    assertThat(visaoAna.parceiro().fotoSuaveUrl()).isEqualTo(UrlDaFoto.suave(fotoBia));
  }

  @Test
  void exclusaoDeContaPreservaConsentimentoNoRetratoERedigeFotoSuave() {
    var ambiente = criarAmbiente(() -> true);
    String encontroId = abrirComFotos(ambiente.salas(), Optional.of(fotoAna), Optional.of(fotoBia));
    ambiente.salas().consentirRevelacaoFoto(ana, true);
    ambiente.salas().consentirRevelacaoFoto(bia, true);

    ambiente.salas().cancelarDaContaExcluida(ana);

    EncontroGravado encerrado = ambiente.encontros().porId(encontroId).orElseThrow();
    assertThat(encerrado.encerradoEm()).isPresent();
    assertThat(encerrado.retrato().consentimentoDeRevelacaoFoto())
        .containsExactlyInAnyOrder(Assento.A, Assento.B);
    assertThat(encerrado.retrato().participantes().get(Assento.A).fotoEleita()).isEmpty();
  }

  @Test
  void controllerDelegaConsentimentoDeRevelacaoFoto() {
    var ambiente = criarAmbiente(() -> true);
    abrirComFotos(ambiente.salas(), Optional.of(fotoAna), Optional.of(fotoBia));
    SessaoAtiva sessaoAna = new SessaoAtiva(UUID.randomUUID(), ana, EstadoConta.ATIVA, false);
    AcessoAoEncontro acesso =
        new AcessoAoEncontro(
            ambiente.memoria(),
            mock(Sessoes.class),
            ambiente.salas(),
            ambiente.base().transacao(),
            mock(Idempotencia.class));
    EncontroController controller = new EncontroController(ambiente.salas(), acesso, json);

    Visao resposta =
        controller.consentirRevelacaoFoto(
            sessaoAna, new Pedidos.ConsentimentoDeRevelacaoFoto(true));

    assertThat(resposta.revelacaoFoto())
        .isEqualTo(new Visao.VisaoRevelacaoFoto(true, true, false, false, false));
  }

  @Test
  void consentimentoAvaliaExperimentoUmaVezForaDaTravaEmAceiteRevogacaoEImagens() throws Exception {
    AtomicBoolean ativo = new AtomicBoolean(true);
    AtomicBoolean salaEsperadaAtiva = new AtomicBoolean(true);
    AtomicInteger chamadasAtivo = new AtomicInteger();
    AtomicReference<Encontro> encontroRef = new AtomicReference<>();
    ExecutorService executor = Executors.newSingleThreadExecutor();
    try {
      ExperimentoDeRevelacaoFoto experimento =
          () -> {
            chamadasAtivo.incrementAndGet();
            Encontro sala = encontroRef.get();
            if (sala != null) {
              try {
                boolean salaAtiva = executor.submit(sala::ativa).get(2, TimeUnit.SECONDS);
                assertThat(salaAtiva).isEqualTo(salaEsperadaAtiva.get());
              } catch (Exception falha) {
                throw new AssertionError("experimento.ativo() executado com a trava presa", falha);
              }
            }
            return ativo.get();
          };
      Encontro encontro = criarEncontroEmAndamento(experimento);
      encontroRef.set(encontro);

      // Aceite: consulta experimento.ativo() exatamente uma vez e fora da trava da sala.
      Visao aceito = encontro.consentirRevelacaoFoto(Assento.A, true);
      assertThat(aceito.revelacaoFoto().voce()).isTrue();
      assertThat(chamadasAtivo.get()).isEqualTo(1);

      // Revogação com experimento desligado e encontroRef ativo: consulta exatamente uma vez
      // fora da trava (inclusive ao publicar estado para os dois assentos) e não bloqueia.
      ativo.set(false);
      chamadasAtivo.set(0);
      Visao revogado = encontro.consentirRevelacaoFoto(Assento.A, false);
      assertThat(revogado.revelacaoFoto().voce()).isFalse();
      assertThat(revogado.revelacaoFoto().disponivel()).isFalse();
      assertThat(chamadasAtivo.get()).isEqualTo(1);

      // consentirImagens também pré-lê experimento.ativo() uma única vez fora da trava.
      chamadasAtivo.set(0);
      Visao imagens = encontro.consentirImagens(Assento.A, true);
      assertThat(imagens.imagens().voce()).isTrue();
      assertThat(imagens.revelacaoFoto().disponivel()).isFalse();
      assertThat(chamadasAtivo.get()).isEqualTo(1);

      // Sala encerrada preserva precedência de exigirAberta antes da checagem do experimento.
      encontro.sair();
      salaEsperadaAtiva.set(false);
      chamadasAtivo.set(0);
      assertThatThrownBy(() -> encontro.consentirRevelacaoFoto(Assento.A, false))
          .isInstanceOfSatisfying(
              ErroDeNegocio.class,
              erro -> assertThat(erro.codigo()).isEqualTo(Codigo.SALA_ENCERRADA));
      assertThat(chamadasAtivo.get()).isEqualTo(1);

      chamadasAtivo.set(0);
      assertThatThrownBy(() -> encontro.consentirRevelacaoFoto(Assento.A, true))
          .isInstanceOfSatisfying(
              ErroDeNegocio.class,
              erro -> assertThat(erro.codigo()).isEqualTo(Codigo.SALA_ENCERRADA));
      assertThat(chamadasAtivo.get()).isEqualTo(1);
    } finally {
      executor.shutdownNow();
    }
  }

  private Encontro criarEncontroEmAndamento(ExperimentoDeRevelacaoFoto experimento) {
    Instant inicio = relogio.instant();
    Estado jogo =
        new Estado(new Fase.Montando(), 2, new Composicao(Map.of()), Set.of(), Optional.empty());
    RetratoGravado retrato =
        new RetratoGravado(
            "EM_ANDAMENTO",
            jogo,
            Map.of(
                Assento.A,
                new ParticipanteGravado(Assento.A, ana, "Ana", Optional.of(fotoAna)),
                Assento.B,
                new ParticipanteGravado(Assento.B, bia, "Bia", Optional.of(fotoBia))),
            Optional.empty(),
            Set.of(),
            Optional.of(new EmAndamento(inicio, Optional.empty())),
            false,
            Set.of());
    EncontroGravado gravado =
        new EncontroGravado(
            UUID.randomUUID().toString(),
            RepositorioDeEncontros.Origem.PUBLICO,
            Terraco.ID,
            Optional.empty(),
            0,
            retrato,
            inicio,
            Optional.of(inicio.plusSeconds(1800)),
            Optional.empty(),
            Optional.empty());
    Encontro.Persistidor persistidor = mock(Encontro.Persistidor.class);
    doAnswer(
            inv -> {
              @SuppressWarnings("unchecked")
              java.util.function.Function<Assento, Visao> visaoDe = inv.getArgument(1);
              visaoDe.apply(Assento.A);
              visaoDe.apply(Assento.B);
              return null;
            })
        .when(persistidor)
        .publicarEstado(org.mockito.ArgumentMatchers.any(), org.mockito.ArgumentMatchers.any());
    return Encontro.gravado(
        gravado,
        Terraco.CENARIO,
        Clock.fixed(inicio, ZoneOffset.UTC),
        LimitesSala.PADRAO,
        LimitesDoEncontro.PADRAO,
        Optional.empty(),
        Map.of(),
        persistidor,
        experimento);
  }

  private String abrirComFotos(Encontros salas, Optional<FotoId> fotoA, Optional<FotoId> fotoB) {
    String id =
        salas.criarPareada(
            ana,
            Apelido.de("Ana"),
            new Cartao(fotoA, Optional.empty()),
            bia,
            Apelido.de("Bia"),
            new Cartao(fotoB, Optional.empty()),
            Terraco.CENARIO);
    salas.consultar(ana).orElseThrow();
    salas.consultar(bia).orElseThrow();
    salas.tocarAbertura(ana);
    salas.tocarAbertura(bia);
    return id;
  }

  private static Visao ultimoEstadoPara(List<Envio> envios, ContaId conta) {
    return envios.stream()
        .filter(e -> e.para().equals(conta) && "encontro.estado".equals(e.evento().nome()))
        .map(e -> (Visao) e.evento().dados())
        .reduce((_, segundo) -> segundo)
        .orElseThrow();
  }

  private record Ambiente(
      FixtureDeSalas.Ambiente base,
      Encontros salas,
      FixtureDeSalas.Memoria memoria,
      FixtureDeSalas.MemoriaDeEncontros encontros,
      List<Envio> envios) {}

  private Ambiente criarAmbiente(ExperimentoDeRevelacaoFoto experimento) {
    FixtureDeSalas.Ambiente base = FixtureDeSalas.ambiente(relogio, LimitesSala.PADRAO);
    List<Envio> envios = new ArrayList<>();
    CanalDeEventos canal = mock(CanalDeEventos.class);
    when(canal.conectadas(org.mockito.ArgumentMatchers.anyCollection())).thenReturn(Set.of());
    doAnswer(
            inv -> {
              envios.addAll(inv.getArgument(0));
              return null;
            })
        .when(canal)
        .publicar(anyList());
    @SuppressWarnings("unchecked")
    ObjectProvider<CanalDeEventos> provedorCanal = mock(ObjectProvider.class);
    when(provedorCanal.getIfAvailable()).thenReturn(canal);
    @SuppressWarnings("unchecked")
    ObjectProvider<ExperimentoDeRevelacaoFoto> provedorExperimento = mock(ObjectProvider.class);
    when(provedorExperimento.getIfAvailable(org.mockito.ArgumentMatchers.any()))
        .thenReturn(experimento);
    Encontros salas =
        new Encontros(
            base.repositorio(),
            base.encontros(),
            relogio::instant,
            LimitesSala.PADRAO,
            LimitesDoEncontro.PADRAO,
            new CatalogoDeCenarios(List.of(Terraco.CENARIO)),
            base.transacao(),
            new GeradorDeIds(relogio, new SecureRandom()),
            provedorCanal,
            mock(ApplicationEventPublisher.class),
            provedorExperimento);
    return new Ambiente(base, salas, base.repositorio(), base.encontros(), envios);
  }
}
