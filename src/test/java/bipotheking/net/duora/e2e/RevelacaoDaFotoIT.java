package bipotheking.net.duora.e2e;

import static bipotheking.net.duora.e2e.Axe.assertSemViolacoes;
import static com.microsoft.playwright.assertions.PlaywrightAssertions.assertThat;
import static org.assertj.core.api.Assertions.assertThat;

import bipotheking.net.duora.conta.ContasDeTeste;
import bipotheking.net.duora.conta.ContasDeTeste.ContaDeTeste;
import bipotheking.net.duora.e2e.NavegadorExtension.Participantes;
import bipotheking.net.duora.e2e.TerracoPagina.PecaDoCenario;
import bipotheking.net.duora.eventos.EntregaEspia;
import bipotheking.net.duora.perfil.FotosDeTeste;
import bipotheking.net.duora.perfil.PerfisDeTeste;
import bipotheking.net.duora.sala.EncontrosDeTeste;
import com.microsoft.playwright.APIResponse;
import com.microsoft.playwright.Locator;
import com.microsoft.playwright.Page;
import com.microsoft.playwright.options.AriaRole;
import com.microsoft.playwright.options.RequestOptions;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.regex.Pattern;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.Order;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestMethodOrder;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.TestPropertySource;

/**
 * Jornada completa da revelação gradual da foto no encontro (Etapa 13): desligada por padrão,
 * ativada pelo piloto em {@code /admin/piloto}, consentimento mútuo + marco de 1 peça cada
 * liberando {@code /suave} com {@code Cache-Control: private, no-store} (mantendo {@code /nitida}
 * em 404), revogação em 1 clique e conformidade WCAG 2.2 AA (axe-core) em desktop e {@code
 * 390×844}.
 */
@Import(EncontrosDeTeste.class)
@TestPropertySource(
    properties = {"duora.admin.emails=mod1@real.example", "duora.admin.sessao-maxima=PT12H"})
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
class RevelacaoDaFotoIT extends ContaE2eBase {

  @Autowired private ContasDeTeste contas;
  @Autowired private PerfisDeTeste perfis;
  @Autowired private FotosDeTeste fotos;
  @Autowired private EncontrosDeTeste encontros;
  @Autowired private EntregaEspia entrega;

  private final Map<TerracoPagina, EncontroDaContaPagina> paginas = new LinkedHashMap<>();

  @BeforeEach
  void prepararPresencaDaFixture() {
    entrega.esquecer();
  }

  @AfterEach
  void limpar() throws Throwable {
    try {
      LimpezaDeJornada.executar(EncontroDaContaPagina.limpezas(paginas.values(), raiz()));
    } finally {
      paginas.clear();
    }
  }

  @Test
  @Order(1)
  void comExperimentoDesligadoControleDeRevelacaoNaoAparece(Participantes participantes) {
    ContaDeTeste contaAna = criarContaComFotoAprovada("Ana");
    ContaDeTeste contaBruno = criarContaComFotoAprovada("Bruno");
    encontros.parear(contaAna, contaBruno);

    TerracoPagina terracoAna = comConta(participantes.novo(), contaAna);
    TerracoPagina terracoBruno = comConta(participantes.novoCelular(), contaBruno);
    EncontroPagina ana = EncontroPagina.de(terracoAna).abrir(raiz());
    EncontroPagina bruno = EncontroPagina.de(terracoBruno).abrir(raiz());

    assertThat(terracoAna.parceiro("Bruno")).isVisible();
    assertThat(terracoBruno.parceiro("Ana")).isVisible();

    assertThat(fotoDoPar(ana.page(), "Foto de Bruno"))
        .hasAttribute("src", Pattern.compile("/borrada$"));
    assertThat(fotoDoPar(bruno.page(), "Foto de Ana"))
        .hasAttribute("src", Pattern.compile("/borrada$"));

    assertThat(regiaoRevelacao(ana.page())).hasCount(0);
    assertThat(regiaoRevelacao(bruno.page())).hasCount(0);
    assertThat(terracoAna.botao("Suavizar foto")).hasCount(0);
    assertThat(terracoBruno.botao("Suavizar foto")).hasCount(0);
  }

  @Test
  @Order(2)
  void jornadaCompletaDeRevelacaoGradualERevogacaoPassaNoAxeDesktopECelular(
      Participantes participantes) {
    ContaDeTeste admin = contas.criarAdmin("mod1@real.example", "Admin Piloto");
    AdminPagina painel =
        AdminPagina.de(Contas.comConta(participantes.novo(), admin, raiz()))
            .abrir(raiz() + "admin/piloto");

    assertThat(painel.page().getByText("Desligado", new Page.GetByTextOptions().setExact(true)))
        .isVisible();
    painel
        .page()
        .waitForResponse(
            resposta ->
                resposta.url().endsWith("/api/admin/piloto/revelacao-gradual")
                    && "PUT".equals(resposta.request().method())
                    && resposta.status() == 204,
            () -> painel.botao("Ligar revelação gradual").click());
    assertThat(painel.page().getByText("Ligado", new Page.GetByTextOptions().setExact(true)))
        .isVisible();

    try {
      ContaDeTeste contaAna = criarContaComFotoAprovada("Ana");
      ContaDeTeste contaBruno = criarContaComFotoAprovada("Bruno");
      encontros.parear(contaAna, contaBruno);

      TerracoPagina terracoAna = comConta(participantes.novo(), contaAna);
      TerracoPagina terracoBruno = comConta(participantes.novoCelular(), contaBruno);
      EncontroPagina ana = EncontroPagina.de(terracoAna).abrir(raiz());
      EncontroPagina bruno = EncontroPagina.de(terracoBruno).abrir(raiz());

      assertThat(terracoAna.parceiro("Bruno")).isVisible();
      assertThat(terracoBruno.parceiro("Ana")).isVisible();

      Locator fotoBrunoParaAna = fotoDoPar(ana.page(), "Foto de Bruno");
      Locator fotoAnaParaBruno = fotoDoPar(bruno.page(), "Foto de Ana");
      assertThat(fotoBrunoParaAna).hasAttribute("src", Pattern.compile("/borrada$"));
      assertThat(fotoAnaParaBruno).hasAttribute("src", Pattern.compile("/borrada$"));

      String urlBorradaBruno = Objects.requireNonNull(fotoBrunoParaAna.getAttribute("src"));
      String urlSuaveBruno = urlBorradaBruno.replaceFirst("/borrada$", "/suave");
      String urlNitidaBruno = urlBorradaBruno.replaceFirst("/borrada$", "/nitida");

      assertThat(terracoAna.botao("Suavizar foto")).isVisible();
      assertThat(terracoBruno.botao("Suavizar foto")).isVisible();
      assertSemOverflowHorizontal(ana.page(), "encontro-revelacao-inicial-desktop");
      assertSemOverflowHorizontal(bruno.page(), "encontro-revelacao-inicial-celular");
      assertSemViolacoes(ana.page(), "encontro-revelacao-inicial-desktop");
      assertSemViolacoes(bruno.page(), "encontro-revelacao-inicial-celular");

      // Apenas Ana aceita: ambos continuam vendo /borrada e /suave retorna 404.
      terracoAna.botao("Suavizar foto").click();
      assertThat(ana.page().getByText("Aguardando Bruno aceitar")).isVisible();
      assertThat(terracoAna.botao("Cancelar")).isVisible();
      assertThat(bruno.page().getByText("Ana propôs suavizar a foto")).isVisible();
      assertThat(terracoBruno.botao("Aceitar")).isVisible();
      assertThat(fotoBrunoParaAna).hasAttribute("src", Pattern.compile("/borrada$"));
      assertThat(fotoAnaParaBruno).hasAttribute("src", Pattern.compile("/borrada$"));
      assertStatusGet(ana.page(), urlSuaveBruno, 404);

      // Bruno aceita antes das peças: continua /borrada até ambos colocarem 1 peça cada.
      terracoBruno.botao("Aceitar").click();
      assertThat(ana.page().getByText("Coloquem ao menos uma peça cada para suavizar a foto"))
          .isVisible();
      assertThat(bruno.page().getByText("Coloquem ao menos uma peça cada para suavizar a foto"))
          .isVisible();
      assertThat(terracoAna.botao("Voltar ao desfoque")).isVisible();
      assertThat(terracoBruno.botao("Voltar ao desfoque")).isVisible();
      assertThat(fotoBrunoParaAna).hasAttribute("src", Pattern.compile("/borrada$"));
      assertThat(fotoAnaParaBruno).hasAttribute("src", Pattern.compile("/borrada$"));
      assertStatusGet(ana.page(), urlSuaveBruno, 404);

      // Ana coloca 1 peça: ainda falta Bruno.
      PecaDoCenario pecaAna = terracoAna.pecaObrigatoriaDoInventario();
      TerracoPagina.Lugar lugarAna = TerracoPagina.lugarPadraoPara(pecaAna);
      terracoAna.colocar(pecaAna, lugarAna, "Ana");
      assertThat(terracoBruno.pecaNaCena(pecaAna, "Ana", lugarAna)).isVisible();
      assertThat(fotoBrunoParaAna).hasAttribute("src", Pattern.compile("/borrada$"));
      assertThat(fotoAnaParaBruno).hasAttribute("src", Pattern.compile("/borrada$"));
      assertStatusGet(ana.page(), urlSuaveBruno, 404);

      // Bruno coloca 1 peça: ambos passam para /suave; /nitida segue 404.
      PecaDoCenario pecaBruno = terracoBruno.pecaObrigatoriaDoInventario();
      TerracoPagina.Lugar lugarBruno = TerracoPagina.lugarPadraoPara(pecaBruno);
      terracoBruno.colocar(pecaBruno, lugarBruno, "Bruno");
      assertThat(terracoAna.pecaNaCena(pecaBruno, "Bruno", lugarBruno)).isVisible();

      assertThat(ana.page().getByText("Foto suavizada pelos dois")).isVisible();
      assertThat(bruno.page().getByText("Foto suavizada pelos dois")).isVisible();
      assertThat(fotoDoPar(ana.page(), "Foto suavemente revelada de Bruno"))
          .hasAttribute("src", Pattern.compile("/suave$"));
      assertThat(fotoDoPar(bruno.page(), "Foto suavemente revelada de Ana"))
          .hasAttribute("src", Pattern.compile("/suave$"));

      APIResponse respostaSuave = ana.page().request().get(absoluta(urlSuaveBruno));
      try {
        assertThat(respostaSuave.status()).isEqualTo(200);
        String cacheControl =
            Objects.requireNonNull(
                respostaSuave.headers().get("cache-control"),
                "Cache-Control ausente na resposta /suave");
        assertThat(cacheControl).contains("private").contains("no-store");
      } finally {
        respostaSuave.dispose();
      }
      assertStatusGet(ana.page(), urlNitidaBruno, 404);

      assertSemOverflowHorizontal(ana.page(), "encontro-revelacao-ativa-desktop");
      assertSemOverflowHorizontal(bruno.page(), "encontro-revelacao-ativa-celular");
      assertSemViolacoes(ana.page(), "encontro-revelacao-ativa-desktop");
      assertSemViolacoes(bruno.page(), "encontro-revelacao-ativa-celular");

      // Bruno clica em "Voltar ao desfoque": ambos voltam imediatamente a /borrada e /suave vira
      // 404.
      terracoBruno.botao("Voltar ao desfoque").click();
      assertThat(fotoDoPar(ana.page(), "Foto de Bruno"))
          .hasAttribute("src", Pattern.compile("/borrada$"));
      assertThat(fotoDoPar(bruno.page(), "Foto de Ana"))
          .hasAttribute("src", Pattern.compile("/borrada$"));
      assertStatusGet(ana.page(), urlSuaveBruno, 404);
    } finally {
      APIResponse desligar =
          painel
              .page()
              .context()
              .request()
              .put(
                  raiz() + "api/admin/piloto/revelacao-gradual",
                  RequestOptions.create()
                      .setHeader("X-Duora", "1")
                      .setData(Map.of("ativa", false)));
      desligar.dispose();
    }
  }

  private ContaDeTeste criarContaComFotoAprovada(String apelido) {
    ContaDeTeste conta = contas.criarAtiva();
    perfis.definir(conta.id(), apelido, FilaPublicaIT.SO_AMIZADE, Optional.empty());
    fotos.enviarAprovada(conta.id());
    return conta;
  }

  private TerracoPagina comConta(TerracoPagina pagina, ContaDeTeste conta) {
    TerracoPagina autenticada = Contas.comConta(pagina, conta, raiz());
    paginas.put(autenticada, new EncontroDaContaPagina(autenticada));
    return autenticada;
  }

  private void assertStatusGet(Page page, String caminhoRelativo, int statusEsperado) {
    APIResponse resposta = page.request().get(absoluta(caminhoRelativo));
    try {
      assertThat(resposta.status()).isEqualTo(statusEsperado);
    } finally {
      resposta.dispose();
    }
  }

  private String absoluta(String caminhoRelativo) {
    String base = raiz().endsWith("/") ? raiz().substring(0, raiz().length() - 1) : raiz();
    return base + caminhoRelativo;
  }

  private static Locator fotoDoPar(Page page, String alt) {
    return page.getByRole(AriaRole.IMG, new Page.GetByRoleOptions().setName(alt).setExact(true));
  }

  private static Locator regiaoRevelacao(Page page) {
    return page.getByRole(
        AriaRole.REGION,
        new Page.GetByRoleOptions().setName("Revelação gradual da foto").setExact(true));
  }

  private static void assertSemOverflowHorizontal(Page page, String rota) {
    String excesso =
        (String)
            page.evaluate(
                """
                () => {
                  const raiz = document.documentElement;
                  return raiz.scrollWidth <= raiz.clientWidth
                      ? "" : `scrollWidth ${raiz.scrollWidth} > clientWidth ${raiz.clientWidth}`;
                }
                """);
    assertThat(excesso).as("overflow horizontal em %s", rota).isEmpty();
  }
}
