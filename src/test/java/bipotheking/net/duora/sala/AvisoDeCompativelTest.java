package bipotheking.net.duora.sala;

import static org.assertj.core.api.Assertions.assertThat;

import bipotheking.net.duora.conta.ContaId;
import bipotheking.net.duora.conta.ContasDeTeste;
import bipotheking.net.duora.conta.ContasDeTeste.ContaDeTeste;
import bipotheking.net.duora.eventos.EntregaEspia;
import bipotheking.net.duora.nucleo.Idioma;
import bipotheking.net.duora.pareamento.MotivoVeto;
import bipotheking.net.duora.pareamento.ParDeContas;
import bipotheking.net.duora.pareamento.VetosDePar;
import bipotheking.net.duora.perfil.PausaDaConta;
import bipotheking.net.duora.push.InscricoesDePush;
import bipotheking.net.duora.sala.dominio.TravaDoAviso;
import bipotheking.net.duora.web.BancoDeTeste;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.time.ZonedDateTime;
import java.util.Base64;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.stream.IntStream;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Import;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * O aviso de "alguém compatível está esperando" rodado à mão, com o banco, a fila de verdade e a
 * outbox. O relógio começa às 9h de São Paulo; quem espera entrou na fila um ciclo (5 s) antes.
 */
@Import(EncontrosDeTeste.class)
class AvisoDeCompativelTest extends BancoDeTeste {

  private static final LocalDate NASCIMENTO = LocalDate.of(1995, 3, 4);
  private static final Duration CICLO = Duration.ofSeconds(5);
  private static final String P256DH = Base64.getUrlEncoder().encodeToString(new byte[65]);
  private static final String AUTH = Base64.getUrlEncoder().encodeToString(new byte[16]);

  @Autowired private AvisoDeCompativel aviso;
  @Autowired private Fila fila;
  @Autowired private ContasDeTeste contas;
  @Autowired private InscricoesDePush inscricoes;
  @Autowired private VetosDePar vetos;
  @Autowired private PausaDaConta pausa;
  @Autowired private AberturaDeEncontro abertura;
  @Autowired private EncontrosDeTeste encontros;
  @Autowired private EntregaEspia espia;
  @Autowired private TransactionTemplate transacao;
  @Autowired private TravaDoAviso trava;

  private int endpoints;

  @BeforeEach
  void preparar() {
    espia.esquecer();
  }

  @AfterEach
  void encerrar() {
    // As salas vivem em memória e o contexto é dividido: nenhuma fica aberta para o teste seguinte.
    for (ContaId conta : todasAsContas()) {
      abertura.encontroAtivoDe(conta).ifPresent(abertura::cancelar);
    }
  }

  @Test
  void avisaCompativelForaDaFila() {
    naFila(contas.criar("Ana", NASCIMENTO));
    ContaDeTeste bia = inscrita(contas.criar("Bia", NASCIMENTO));
    relogio.avancar(CICLO);

    int avisadas = aviso.executar();

    assertThat(avisadas).isEqualTo(1);
    assertThat(titularesNaOutbox()).containsExactly("push:" + bia.id());
  }

  @Test
  void naoAvisaQuemEstaNaFila() {
    inscrita(naFila(contas.criar("Ana", NASCIMENTO)));
    inscrita(naFila(contas.criar("Bia", NASCIMENTO)));
    relogio.avancar(CICLO);

    aviso.executar();

    assertThat(titularesNaOutbox()).isEmpty();
  }

  @Test
  void naoAvisaQuemEstaNumEncontro() {
    ContaDeTeste ana = inscrita(contas.criar("Ana", NASCIMENTO));
    encontros.parear(ana, contas.criar("Bia", NASCIMENTO));
    naFila(contas.criar("Caio", NASCIMENTO));
    relogio.avancar(CICLO);

    aviso.executar();

    assertThat(titularesNaOutbox()).isEmpty();
  }

  @Test
  void naoAvisaIncompativel() {
    ContaDeTeste ana = contas.criar("Ana", NASCIMENTO);
    ContaDeTeste bia = contas.criar("Bia", NASCIMENTO);
    soNamoro(ana, "MULHER", "HOMEM");
    soNamoro(bia, "MULHER", "HOMEM");
    naFila(ana);
    inscrita(bia);
    relogio.avancar(CICLO);

    aviso.executar();

    assertThat(titularesNaOutbox()).isEmpty();
  }

  @Test
  void naoAvisaQuemNaoFalaOIdiomaDeQuemEspera() {
    naFila(contas.criar("Ana", NASCIMENTO));
    ContaDeTeste bia = inscrita(contas.criar("Bia", NASCIMENTO));
    contas.falar(bia.id(), Idioma.EN);
    relogio.avancar(CICLO);

    aviso.executar();

    assertThat(titularesNaOutbox()).isEmpty();
  }

  @Test
  void naoAvisaParVetado() {
    ContaDeTeste ana = naFila(contas.criar("Ana", NASCIMENTO));
    ContaDeTeste bia = inscrita(contas.criar("Bia", NASCIMENTO));
    vetos.vetar(ParDeContas.de(ana.id(), bia.id()), MotivoVeto.NAO);
    relogio.avancar(CICLO);

    aviso.executar();

    assertThat(titularesNaOutbox()).isEmpty();
  }

  @Test
  void naoAvisaQuemChegouNesteCiclo() {
    naFila(contas.criar("Ana", NASCIMENTO));
    inscrita(contas.criar("Bia", NASCIMENTO));
    relogio.avancar(Duration.ofSeconds(4));

    aviso.executar();

    assertThat(titularesNaOutbox()).isEmpty();
  }

  @Test
  void naoAvisaDuasVezesEm24h() {
    naFila(contas.criar("Ana", NASCIMENTO));
    inscrita(contas.criar("Bia", NASCIMENTO));
    relogio.avancar(CICLO);
    aviso.executar();
    relogio.avancar(Duration.ofHours(23).plusMinutes(59));

    aviso.executar();

    assertThat(titularesNaOutbox()).hasSize(1);
  }

  @Test
  void avisaDeNovoCom24h() {
    naFila(contas.criar("Ana", NASCIMENTO));
    inscrita(contas.criar("Bia", NASCIMENTO));
    relogio.avancar(CICLO);
    aviso.executar();
    relogio.avancar(Duration.ofHours(24));

    aviso.executar();

    assertThat(titularesNaOutbox()).hasSize(2);
  }

  @ParameterizedTest(name = "{0} → avisa: {1}")
  @CsvSource({"21:59, true", "22:00, false", "07:59, false", "08:00, true"})
  void naoAvisaEntre22hE8h(String hora, boolean avisa) {
    Instant naHora = OffsetDateTime.parse("2026-11-22T" + hora + ":00-03:00").toInstant();
    relogio.ajustar(naHora.minus(CICLO));
    naFila(contas.criar("Ana", NASCIMENTO));
    inscrita(contas.criar("Bia", NASCIMENTO));
    relogio.ajustar(naHora);

    aviso.executar();

    assertThat(titularesNaOutbox()).hasSize(avisa ? 1 : 0);
  }

  /** Auckland está um dia à frente; as datas cobrem os dois lados do horário de verão. */
  @ParameterizedTest(name = "{0} {1} {2} → avisa: {3}")
  @CsvSource({
    "America/New_York, 2026-12-10, 07:59, false",
    "America/New_York, 2026-12-10, 08:00, true",
    "America/New_York, 2026-12-10, 21:59, true",
    "America/New_York, 2026-12-10, 22:00, false",
    "America/New_York, 2027-07-10, 07:59, false",
    "America/New_York, 2027-07-10, 08:00, true",
    "Europe/Lisbon, 2026-12-10, 07:59, false",
    "Europe/Lisbon, 2026-12-10, 08:00, true",
    "Europe/Lisbon, 2026-12-10, 21:59, true",
    "Europe/Lisbon, 2026-12-10, 22:00, false",
    "Europe/Lisbon, 2027-07-10, 21:59, true",
    "Europe/Lisbon, 2027-07-10, 22:00, false",
    "Pacific/Auckland, 2026-12-10, 07:59, false",
    "Pacific/Auckland, 2026-12-10, 08:00, true",
    "Pacific/Auckland, 2026-12-10, 21:59, true",
    "Pacific/Auckland, 2026-12-10, 22:00, false",
    "Pacific/Auckland, 2027-07-10, 07:59, false",
    "Pacific/Auckland, 2027-07-10, 08:00, true"
  })
  void avisaDas8hAs22hNoFusoDaPessoa(String fuso, LocalDate dia, LocalTime hora, boolean avisa) {
    Instant naHora = ZonedDateTime.of(dia, hora, ZoneId.of(fuso)).toInstant();
    relogio.ajustar(naHora.minus(CICLO));
    naFila(contas.criar("Ana", NASCIMENTO));
    noFuso(inscrita(contas.criar("Bia", NASCIMENTO)), fuso);
    relogio.ajustar(naHora);

    aviso.executar();

    assertThat(titularesNaOutbox()).hasSize(avisa ? 1 : 0);
  }

  /** Com o filtro na consulta, quem dorme não gasta as páginas da rodada. */
  @Test
  void quemDormeNaoOcupaAPaginaDeCandidatas() {
    naFila(contas.criar("Ana", NASCIMENTO));
    int queDormem = AvisoDeCompativel.PAGINAS_POR_RODADA * 50 + 1;
    IntStream.rangeClosed(1, queDormem)
        .forEach(i -> noFuso(inscrita(contas.criar("Dorme " + i, NASCIMENTO)), "Pacific/Auckland"));
    ContaDeTeste acordada = inscrita(contas.criar("Bia", NASCIMENTO));
    jdbc.sql("update push_inscricao set ultimo_aviso_em = :antes where conta_id = :conta")
        .param("antes", OffsetDateTime.ofInstant(INICIO.minus(Duration.ofDays(9)), ZoneOffset.UTC))
        .param("conta", acordada.id().valor())
        .update();
    // 12h05 de São Paulo, 4h05 de Auckland.
    relogio.avancar(Duration.ofHours(3).plusMinutes(5));

    aviso.executar();

    assertThat(titularesNaOutbox()).containsExactly("push:" + acordada.id());
  }

  /** Um nome gravado que ninguém conhece silencia só aquela pessoa, sem derrubar a rodada. */
  @Test
  void fusoInvalidoNoBancoNaoDerrubaARodada() {
    naFila(contas.criar("Ana", NASCIMENTO));
    noFuso(inscrita(contas.criar("Caio", NASCIMENTO)), "Marte/Olympus");
    ContaDeTeste bia = inscrita(contas.criar("Bia", NASCIMENTO));
    relogio.avancar(CICLO);

    aviso.executar();

    assertThat(titularesNaOutbox()).contains("push:" + bia.id());
  }

  /** Vale o fuso conhecido do navegador renovado por último; o sem fuso não o apaga. */
  @Test
  void comVariosNavegadoresValeOFusoConhecidoMaisRecente() {
    naFila(contas.criar("Ana", NASCIMENTO));
    ContaDeTeste bia = noFuso(inscrita(contas.criar("Bia", NASCIMENTO)), "Europe/Lisbon");
    relogio.avancar(Duration.ofMinutes(1));
    inscrita(bia);
    jdbc.sql(
            """
            update push_inscricao set fuso = 'Pacific/Auckland'
            where atualizada_em = (select max(atualizada_em) from push_inscricao)
            """)
        .update();
    relogio.avancar(Duration.ofMinutes(1));
    inscrita(bia);
    // 12h02 de São Paulo, 15h02 de Lisboa e 4h02 de Auckland.
    relogio.avancar(Duration.ofHours(3));

    aviso.executar();

    assertThat(titularesNaOutbox()).isEmpty();
  }

  @Test
  void naoAvisaContaPausada() {
    naFila(contas.criar("Ana", NASCIMENTO));
    ContaDeTeste bia = inscrita(contas.criar("Bia", NASCIMENTO));
    pausa.pausar(bia.id());
    relogio.avancar(CICLO);

    aviso.executar();

    assertThat(titularesNaOutbox()).isEmpty();
  }

  @Test
  void naoAvisaSemInscricao() {
    naFila(contas.criar("Ana", NASCIMENTO));
    contas.criar("Bia", NASCIMENTO);
    relogio.avancar(CICLO);

    int avisadas = aviso.executar();

    assertThat(avisadas).isZero();
  }

  @Test
  void respeitaOMaximoPorRodada() {
    naFila(contas.criar("Ana", NASCIMENTO));
    IntStream.rangeClosed(1, 51).forEach(i -> inscrita(contas.criar("Bia " + i, NASCIMENTO)));
    relogio.avancar(CICLO);

    aviso.executar();

    assertThat(titularesNaOutbox()).hasSize(50).doesNotHaveDuplicates();
  }

  @Test
  void avisaElegivelDepoisDeUmaRodadaCheiaDeInelegiveis() {
    naFila(contas.criar("Ana", NASCIMENTO));
    IntStream.rangeClosed(1, 51).forEach(i -> inscrita(contas.criar("Bia " + i, NASCIMENTO)));
    ContaId ultimaNaOrdem = ultimaInscritaNaOrdemDoBanco();
    todasAsInscritas().stream()
        .filter(conta -> !conta.equals(ultimaNaOrdem))
        .forEach(pausa::pausar);
    relogio.avancar(CICLO);

    aviso.executar();

    assertThat(titularesNaOutbox()).containsExactly("push:" + ultimaNaOrdem);
  }

  @Test
  void naoAvisaQuemTemConviteAberto() {
    ContaDeTeste ana = inscrita(contas.criar("Ana", NASCIMENTO));
    abertura.abrirPrivado(ana.id(), "terraco");
    naFila(contas.criar("Bia", NASCIMENTO));
    relogio.avancar(CICLO);

    aviso.executar();

    assertThat(titularesNaOutbox()).isEmpty();
  }

  @Test
  void naoAvisaComATravaDeOutraRodada() throws Exception {
    naFila(contas.criar("Ana", NASCIMENTO));
    inscrita(contas.criar("Bia", NASCIMENTO));
    relogio.avancar(CICLO);
    CountDownLatch travada = new CountDownLatch(1);
    CountDownLatch liberar = new CountDownLatch(1);
    ExecutorService executor = Executors.newSingleThreadExecutor();
    try {
      Future<?> outra =
          executor.submit(() ->
              transacao.executeWithoutResult(_ -> {
                trava.travar();
                travada.countDown();
                aguardar(liberar);
              }));
      aguardar(travada);

      aviso.executar();
      liberar.countDown();
      outra.get(10, TimeUnit.SECONDS);
    } finally {
      executor.shutdownNow();
    }

    assertThat(titularesNaOutbox()).isEmpty();
  }

  @Test
  void rollbackNaoDeixaPushNaOutbox() {
    naFila(contas.criar("Ana", NASCIMENTO));
    inscrita(contas.criar("Bia", NASCIMENTO));
    relogio.avancar(CICLO);

    transacao.executeWithoutResult(status -> {
      aviso.executar();
      status.setRollbackOnly();
    });

    assertThat(titularesNaOutbox()).isEmpty();
  }

  private ContaDeTeste naFila(ContaDeTeste conta) {
    fila.entrar(conta.id(), Optional.empty());
    return conta;
  }

  private ContaDeTeste inscrita(ContaDeTeste conta) {
    endpoints++;
    inscricoes.inscrever(
        conta.id(), "https://fcm.googleapis.com/fcm/send/aviso-" + endpoints, P256DH, AUTH, null);
    return conta;
  }

  private ContaDeTeste noFuso(ContaDeTeste conta, String fuso) {
    jdbc.sql("update push_inscricao set fuso = :fuso where conta_id = :conta")
        .param("fuso", fuso)
        .param("conta", conta.id().valor())
        .update();
    return conta;
  }

  private void soNamoro(ContaDeTeste conta, String genero, String interesse) {
    jdbc.sql("update perfil set quer_namoro = true, quer_amizade = false where conta_id = :conta")
        .param("conta", conta.id().valor())
        .update();
    jdbc.sql(
            """
            insert into namoro (conta_id, genero, interesses, consentido_em)
            values (:conta, :genero, array[:interesse], :agora)
            """)
        .param("conta", conta.id().valor())
        .param("genero", genero)
        .param("interesse", interesse)
        .param("agora", OffsetDateTime.ofInstant(INICIO, ZoneOffset.UTC))
        .update();
  }

  private List<String> titularesNaOutbox() {
    return jdbc.sql("select titular from outbox where tipo = 'push'").query(String.class).list();
  }

  /** A última inscrita na ordem do banco ({@code uuid} do PostgreSQL), todas sem aviso. */
  private ContaId ultimaInscritaNaOrdemDoBanco() {
    return jdbc.sql("select conta_id from push_inscricao order by conta_id desc limit 1")
        .query((rs, linha) -> new ContaId(rs.getObject(1, UUID.class)))
        .single();
  }

  private List<ContaId> todasAsInscritas() {
    return jdbc.sql("select distinct conta_id from push_inscricao")
        .query((rs, linha) -> new ContaId(rs.getObject("conta_id", UUID.class)))
        .list();
  }

  private static void aguardar(CountDownLatch trava) {
    try {
      if (!trava.await(10, TimeUnit.SECONDS)) {
        throw new IllegalStateException("A outra thread não chegou");
      }
    } catch (InterruptedException interrompida) {
      Thread.currentThread().interrupt();
      throw new IllegalStateException(interrompida);
    }
  }

  private List<ContaId> todasAsContas() {
    return jdbc.sql("select id from conta")
        .query((rs, linha) -> new ContaId(rs.getObject("id", UUID.class)))
        .list();
  }
}
