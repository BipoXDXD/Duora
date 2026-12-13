package bipotheking.net.duora.moderacao;

import static org.assertj.core.api.Assertions.assertThat;

import bipotheking.net.duora.conta.ContasDeTeste;
import bipotheking.net.duora.conta.ContasDeTeste.ContaDeTeste;
import bipotheking.net.duora.conta.EstadoConta;
import bipotheking.net.duora.moderacao.dominio.OrigemCasoAbuso;
import bipotheking.net.duora.perfil.FotosDeTeste;
import bipotheking.net.duora.web.ArmazemDeImagens;
import bipotheking.net.duora.web.BancoDeTeste;
import bipotheking.net.duora.web.ImagemProcessada;
import bipotheking.net.duora.web.ProcessadorDeImagem;
import bipotheking.net.duora.web.Variante;
import java.io.ByteArrayInputStream;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.context.TestPropertySource;
import org.springframework.transaction.support.TransactionTemplate;

@TestPropertySource(
    properties = {
      "duora.admin.emails=Chefe+filtro@Real.Example",
      "duora.admin.sessao-maxima=PT12H"
    })
class CasosDeAbusoAutomaticoTest extends BancoDeTeste {

  private static final LocalDate NASCIMENTO = LocalDate.of(1993, 9, 10);

  @Autowired private RespostaACsamDeModeracao respostaACsam;
  @Autowired private CasosDeAbusoInfantil casos;
  @Autowired private AlertaDaFila alerta;
  @Autowired private Auditoria auditoria;
  @Autowired private ContasDeTeste contas;
  @Autowired private ArmazemDeImagens armazem;
  @Autowired private ProcessadorDeImagem processador;
  @Autowired private TransactionTemplate transacao;

  private final List<UUID> imagens = new ArrayList<>();

  @AfterEach
  void limparImagens() {
    for (UUID id : imagens) {
      armazem.apagar("abuso", id);
    }
    imagens.clear();
  }

  @Test
  void aberturaAutomaticaViaRespostaPreservaEmAbusoSuspendeContaEDisparaAlerta() {
    ContaDeTeste suspeita = contas.criar("Suspeita", NASCIMENTO);

    try (ImagemProcessada proc = processarRetrato()) {
      respostaACsam.registrar(suspeita.id().valor(), proc, "harmful-abusive-material");
    }

    Map<String, Object> linha =
        jdbc.sql(
                """
                select id, imagem_id, origem, conta_suspeita, denuncia_id, categoria_armazem,
                       criado_por, classificacao
                from caso_abuso_infantil
                """)
            .query()
            .singleRow();
    UUID casoId = (UUID) linha.get("id");
    UUID imagemId = (UUID) linha.get("imagem_id");
    imagens.add(imagemId);

    assertThat(linha.get("origem")).isEqualTo("HASH_CSAM");
    assertThat(linha.get("conta_suspeita")).isEqualTo(suspeita.id().valor());
    assertThat(linha.get("denuncia_id")).isNull();
    assertThat(linha.get("categoria_armazem")).isEqualTo("abuso");
    assertThat(linha.get("criado_por")).isNull();
    assertThat(linha.get("classificacao")).isEqualTo("harmful-abusive-material");

    assertThat(armazem.ler("abuso", imagemId, Variante.NITIDA)).isPresent();
    assertThat(armazem.ler("abuso", imagemId, Variante.BORRADA)).isPresent();

    assertThat(
            jdbc.sql("select estado from conta where id = :id")
                .param("id", suspeita.id().valor())
                .query(String.class)
                .single())
        .isEqualTo(EstadoConta.SUSPENSA.name());
    assertThat(
            jdbc.sql("select count(*) from sessao where conta_id = :id")
                .param("id", suspeita.id().valor())
                .query(Long.class)
                .single())
        .isZero();
    assertThat(auditoria.pagina(Optional.empty(), 10).itens()).isEmpty();

    List<CasoDeAbusoResumo> pendentes = casos.pendentes(0);
    assertThat(pendentes)
        .singleElement()
        .satisfies(resumo -> {
          assertThat(resumo.id()).isEqualTo(casoId);
          assertThat(resumo.origem()).isEqualTo(OrigemCasoAbuso.HASH_CSAM);
          assertThat(resumo.classificacao()).isEqualTo("harmful-abusive-material");
        });
    assertThat(casos.detalhe(casoId))
        .isPresent()
        .get()
        .satisfies(detalhe -> {
          assertThat(detalhe.origem()).isEqualTo(OrigemCasoAbuso.HASH_CSAM);
          assertThat(detalhe.classificacao()).isEqualTo("harmful-abusive-material");
          assertThat(detalhe.contaSuspeitaApelido()).isEqualTo("Suspeita");
          assertThat(detalhe.materialDisponivel()).isTrue();
        });

    alerta.verificar();
    assertThat(
            jdbc.sql("select count(*) from outbox where tipo = :tipo")
                .param("tipo", EmailDeAlertaDaFila.TIPO)
                .query(Long.class)
                .single())
        .isEqualTo(1);
  }

  @Test
  void classificacaoLongaOuEmBrancoENormalizadaParaLimitesDoBanco() {
    ContaDeTeste suspeita1 = contas.criar("Suspeita1", NASCIMENTO);
    ContaDeTeste suspeita2 = contas.criar("Suspeita2", NASCIMENTO);
    String longa = "  " + "x".repeat(80) + "  ";

    UUID casoLongo;
    UUID casoBranco;
    try (ImagemProcessada proc1 = processarRetrato();
        ImagemProcessada proc2 = processarRetrato()) {
      casoLongo = casos.abrirAutomatico(suspeita1.id(), proc1, longa);
      casoBranco = casos.abrirAutomatico(suspeita2.id(), proc2, "   ");
    }

    CasoDeAbusoDetalhe detalheLongo = casos.detalhe(casoLongo).orElseThrow();
    imagens.add(detalheLongo.imagemId());
    assertThat(detalheLongo.classificacao()).isEqualTo("x".repeat(60));

    CasoDeAbusoDetalhe detalheBranco = casos.detalhe(casoBranco).orElseThrow();
    imagens.add(detalheBranco.imagemId());
    assertThat(detalheBranco.classificacao()).isNotBlank();
    assertThat(detalheBranco.classificacao().length()).isBetween(1, 60);
  }

  @Test
  void rollbackApagaArquivosPreservadosEmAbusoEReverteSuspensao() {
    ContaDeTeste suspeita = contas.criar("Suspeita", NASCIMENTO);
    UUID[] imagemCapturada = new UUID[1];

    transacao.executeWithoutResult(status -> {
      try (ImagemProcessada proc = processarRetrato()) {
        UUID casoId = casos.abrirAutomatico(suspeita.id(), proc, "csam");
        UUID imagemId =
            jdbc.sql("select imagem_id from caso_abuso_infantil where id = :id")
                .param("id", casoId)
                .query(UUID.class)
                .single();
        imagemCapturada[0] = imagemId;
        imagens.add(imagemId);
        assertThat(armazem.ler("abuso", imagemId, Variante.NITIDA)).isPresent();
        assertThat(armazem.ler("abuso", imagemId, Variante.BORRADA)).isPresent();
      }
      status.setRollbackOnly();
    });

    UUID imagemId = imagemCapturada[0];
    assertThat(imagemId).isNotNull();
    assertThat(armazem.ler("abuso", imagemId, Variante.NITIDA)).isEmpty();
    assertThat(armazem.ler("abuso", imagemId, Variante.BORRADA)).isEmpty();
    assertThat(jdbc.sql("select count(*) from caso_abuso_infantil").query(Long.class).single())
        .isZero();
    assertThat(
            jdbc.sql("select estado from conta where id = :id")
                .param("id", suspeita.id().valor())
                .query(String.class)
                .single())
        .isEqualTo(EstadoConta.ATIVA.name());
  }

  @Test
  void aberturaManualRejeitaOrigemHashCsam() {
    ContaDeTeste admin = contas.criarAdmin("Chefe+filtro@Real.Example", "Admin");

    org.assertj.core.api.Assertions.assertThatThrownBy(() ->
            casos.abrir(
                admin.id(),
                UUID.randomUUID(),
                OrigemCasoAbuso.HASH_CSAM,
                Optional.empty(),
                Optional.empty()))
        .isInstanceOf(IllegalArgumentException.class);
  }

  private ImagemProcessada processarRetrato() {
    return processador.processar(
        new ByteArrayInputStream(FotosDeTeste.fixture(FotosDeTeste.RETRATO)));
  }
}
