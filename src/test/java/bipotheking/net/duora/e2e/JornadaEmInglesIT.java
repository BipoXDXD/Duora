package bipotheking.net.duora.e2e;

import static com.microsoft.playwright.assertions.PlaywrightAssertions.assertThat;
import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

import bipotheking.net.duora.conta.ContasDeTeste;
import bipotheking.net.duora.conta.ContasDeTeste.ContaDeTeste;
import bipotheking.net.duora.e2e.NavegadorExtension.ComAudioSimulado;
import bipotheking.net.duora.e2e.NavegadorExtension.Participantes;
import bipotheking.net.duora.e2e.VozPagina.EstatisticasDeVoz;
import bipotheking.net.duora.notificacao.MensagemDeEmail;
import bipotheking.net.duora.perfil.PerfisDeTeste;
import com.microsoft.playwright.Locator;
import com.microsoft.playwright.Page;
import com.microsoft.playwright.options.AriaRole;
import com.microsoft.playwright.options.RequestOptions;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Pattern;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.function.Executable;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

/**
 * O site num navegador em inglês, sem o cookie {@code idioma}: cada tela abre pelo título em inglês
 * e não mostra nem lê em voz alta nada em português, e duas pessoas vão do cadastro à conexão, com
 * voz no encontro, sem sair do inglês.
 */
@ComAudioSimulado
class JornadaEmInglesIT extends ContaE2eBase {

  /** Palavras sem acento que só existem em português e são comuns nas telas. */
  private static final Set<String> COMUNS =
      Set.of(
          "agora",
          "ainda",
          "aqui",
          "cancelar",
          "conta",
          "convite",
          "criar",
          "das",
          "dos",
          "ela",
          "ele",
          "em",
          "encontro",
          "entrar",
          "enviar",
          "fechar",
          "fila",
          "foto",
          "mensagem",
          "meu",
          "minha",
          "nome",
          "outra",
          "para",
          "pela",
          "pelo",
          "perfil",
          "pessoa",
          "quando",
          "sair",
          "sem",
          "seu",
          "sua",
          "terraço",
          "uma",
          "voltar",
          "voz");

  private static final Pattern ACENTO = Pattern.compile("[áàâãéêíóôõúç]");
  private static final Pattern PALAVRA = Pattern.compile("\\p{L}+");

  /**
   * O órgão brasileiro, as cidades, os endereços e o nome do idioma no seletor ficam como são nos
   * dois idiomas.
   */
  private static final Pattern NAO_SE_TRADUZ =
      Pattern.compile(
          "https?://\\S+|\\S+@\\S+|/denunciar|Português|Brasília|São Paulo|Autoridade Nacional de Proteção de Dados");

  /** O que a pessoa vê, mais o título da aba e os nomes que o leitor de tela anuncia. */
  private static final String TEXTOS_DA_TELA =
      """
      () => [
        document.title,
        document.body.innerText,
        ...[...document.body.querySelectorAll('*')].flatMap((e) =>
          ['aria-label', 'aria-description', 'alt', 'title', 'placeholder']
            .map((nome) => e.getAttribute(nome) ?? '')),
      ].join('\\n')
      """;

  @Autowired private ContasDeTeste contas;
  @Autowired private PerfisDeTeste perfis;

  /** Quem pode estar na fila no fim do teste: sai, para não ser par de alguém do teste seguinte. */
  private final List<TerracoPagina> naFila = new ArrayList<>();

  private final List<EncontroDaContaPagina> paginas = new ArrayList<>();

  @DynamicPropertySource
  static void cicloCurto(DynamicPropertyRegistry registro) {
    registro.add("duora.pareamento.ciclo", () -> "PT1S");
  }

  @AfterEach
  void limpar() throws Throwable {
    List<Executable> etapas = new ArrayList<>();
    for (TerracoPagina pessoa : naFila) {
      etapas.add(() -> sairDaFila(pessoa));
    }
    etapas.addAll(EncontroDaContaPagina.limpezas(paginas, raiz()));
    LimpezaDeJornada.executar(etapas);
  }

  @ParameterizedTest
  @CsvSource({
    "entrar, Sign in to Duora",
    "termos, Terms of Use",
    "privacidade, Privacy Policy",
    "seguranca, Safety Center",
    "denunciar, Report",
  })
  void telaPublica(String caminho, String titulo, Participantes participantes) {
    Page page = emIngles(participantes).page();
    TurnstileFalso.instalar(page);

    page.navigate(raiz() + caminho);

    assertThat(tituloDe(page)).containsText(titulo);
    assertSoIngles(page);
    assertThat(page.evaluate("() => document.documentElement.lang")).isEqualTo("en-US");
  }

  @ParameterizedTest
  @CsvSource({
    "conta, My account",
    "perfil, My profile",
    "perfil/preferencias, Hangout preferences",
    "encontrar, Meet someone",
    "encontrar/convite, Create invite",
    "conexoes, Connections",
  })
  void telaDeQuemEntrou(String caminho, String titulo, Participantes participantes) {
    Page page = comConta(participantes, "Ana").page();

    page.navigate(raiz() + caminho);

    assertThat(tituloDe(page)).containsText(titulo);
    assertSoIngles(page);
  }

  @Test
  void terracoAberto(Participantes participantes) {
    TerracoPagina ana = emIngles(participantes).abrir(raiz());

    assertThat(ana.botao("Create a terrace")).isVisible();
    assertSoIngles(ana.page());

    ana.page().getByLabel("Your nickname").fill("Ana");
    ana.botao("Create a terrace").click();

    assertThat(ana.botao("Copy invite")).isVisible();
    assertSoIngles(ana.page());
  }

  @Test
  void doCadastroAConexaoPassandoPelaVoz(Participantes participantes) {
    TerracoPagina ana = cadastrar(participantes, "Ana");
    TerracoPagina bruno = cadastrar(participantes, "Bruno");

    tocar(ana.abrir(raiz() + "encontrar"), "Join the queue");
    assertTitulo(ana, "In the queue");
    tocar(bruno.abrir(raiz() + "encontrar"), "Join the queue");
    for (TerracoPagina pessoa : List.of(ana, bruno)) {
      assertThat(pessoa.botao("Ask to end")).isVisible();
      assertThat(pessoa.botao("Report")).isVisible();
      assertSoIngles(pessoa.page());
    }

    conversarPorVoz(ana, bruno);

    ana.page().getByLabel("Message", new Page.GetByLabelOptions().setExact(true)).fill("Hi!");
    tocar(ana, "Send");
    assertThat(bruno.page().getByText("Hi!", new Page.GetByTextOptions().setExact(true)))
        .isVisible();

    tocar(ana, "Ask to end");
    // O painel de voz também tem um "End".
    tocar(
        bruno
            .page()
            .getByRole(AriaRole.GROUP, new Page.GetByRoleOptions().setName("Ana"))
            .getByRole(
                AriaRole.BUTTON, new Locator.GetByRoleOptions().setName("End").setExact(true)));
    for (TerracoPagina pessoa : List.of(ana, bruno)) {
      assertThat(tituloDe(pessoa.page())).containsText("Want to keep talking with");
      assertSoIngles(pessoa.page());
    }

    ana.botao("Yes, I want to connect").click();
    assertThat(ana.page().getByText("Your answer is saved.")).isVisible();
    bruno.botao("Yes, I want to connect").click();
    for (TerracoPagina pessoa : List.of(ana, bruno)) {
      assertThat(tituloDe(pessoa.page())).hasText("You two are connected.");
      assertSoIngles(pessoa.page());
    }
  }

  /** Carla, que fala inglês, é par de Ana: a fila anda, e só o idioma segura Bruno. */
  @Test
  void pessoasSemIdiomaEmComumNaoSaoPareadas(Participantes participantes) {
    TerracoPagina ana = comPerfilNovo(participantes, "Ana");
    TerracoPagina carla = comPerfilNovo(participantes, "Carla");
    TerracoPagina bruno =
        paraAFila(Contas.comConta(participantes.novo(), contas.criarVerificada(), raiz()));
    PerfilPagina perfilDeBruno = PerfilPagina.de(bruno).abrirMeuPerfil(raiz());
    perfilDeBruno.preencherPerfil("Bruno", Set.of("Amizade"), "");
    perfilDeBruno.salvarPerfil();

    tocar(ana.abrir(raiz() + "encontrar"), "Join the queue");
    assertTitulo(ana, "In the queue");
    EncontrarPagina.de(bruno).abrir(raiz()).entrarNaFilaPublica();
    // O ciclo de 1 s roda algumas vezes com os dois na fila.
    ana.page().waitForTimeout(4_000);
    assertThat(ana.page()).hasURL(raiz() + "encontrar/fila");
    assertThat(bruno.page()).hasURL(raiz() + "encontrar/fila");

    tocar(carla.abrir(raiz() + "encontrar"), "Join the queue");

    assertThat(ana.page()).hasURL(raiz() + "encontro");
    assertThat(carla.page()).hasURL(raiz() + "encontro");
    assertThat(bruno.page()).hasURL(raiz() + "encontrar/fila");
  }

  private TerracoPagina comPerfilNovo(Participantes participantes, String apelido) {
    ContaDeTeste conta = contas.criarVerificada();
    contas.usarIngles(conta.id());
    TerracoPagina pessoa = paraAFila(Contas.comConta(emIngles(participantes), conta, raiz()));
    pessoa.abrir(raiz() + "perfil");
    montarPerfil(pessoa, apelido);
    return pessoa;
  }

  private TerracoPagina paraAFila(TerracoPagina pessoa) {
    naFila.add(pessoa);
    paginas.add(new EncontroDaContaPagina(pessoa));
    return pessoa;
  }

  /** Uma conta nova, do pedido do link ao perfil salvo, só pela tela e pelo e-mail. */
  private TerracoPagina cadastrar(Participantes participantes, String apelido) {
    TerracoPagina pessoa = participantes.novoEmIngles(VozPagina.sondas(false, false));
    participantes.permitirMicrofone(pessoa);
    naFila.add(pessoa);
    Page page = pessoa.page();
    TurnstileFalso.instalar(page);
    String email = emailNovo();

    pessoa.abrir(raiz() + "entrar");
    page.getByLabel("Your email").fill(email);
    page.waitForResponse("**/api/conta/entrar", () -> tocar(pessoa, "Send link"));
    assertSoIngles(page);
    String link = linkRecebido(email);
    MensagemDeEmail mensagem = emailRecebido(email);
    assertThat(portuguesEm(mensagem.assunto() + "\n" + mensagem.texto())).isEmpty();

    pessoa.abrir(link);
    assertTitulo(pessoa, "Confirm sign-in");
    tocar(pessoa, "Sign in");

    assertTitulo(pessoa, "Almost there");
    paginas.add(new EncontroDaContaPagina(pessoa));
    page.getByLabel("Date of birth").fill("1990-05-10");
    marcar(page, "I've read and accept the Terms of Use and Privacy Policy");
    tocar(pessoa, "Finish signing up");

    assertTitulo(pessoa, "Confirm your age");
    marcar(page, "I agree to the use of my image to confirm my age");
    tocar(pessoa, "Start selfie");
    tocar(pessoa, "Simulate capture");
    assertThat(page.getByText("Age confirmed")).isVisible();
    assertSoIngles(page);
    page.getByRole(AriaRole.LINK, new Page.GetByRoleOptions().setName("Set up my profile")).click();

    montarPerfil(pessoa, apelido);
    return pessoa;
  }

  /** O perfil novo, já aberto: só amizade e o idioma falado que vem marcado, o do site. */
  private static void montarPerfil(TerracoPagina pessoa, String apelido) {
    Page page = pessoa.page();
    assertTitulo(pessoa, "My profile");
    Locator idiomas =
        page.getByRole(AriaRole.GROUP, new Page.GetByRoleOptions().setName("Languages you speak"));
    assertThat(caixa(idiomas, "English")).isChecked();
    assertThat(caixa(idiomas, "Portuguese")).not().isChecked();
    page.getByLabel("Nickname").fill(apelido);
    marcar(page, "Friendship");
    tocar(pessoa, "Save profile");
    assertThat(page.getByText("Profile saved.")).isVisible();
    assertSoIngles(page);
  }

  private static Locator caixa(Locator grupo, String nome) {
    return grupo.getByRole(
        AriaRole.CHECKBOX, new Locator.GetByRoleOptions().setName(nome).setExact(true));
  }

  /** Os dois entram na voz e Bruno ouve Ana. O WebKit do Playwright não tem captura simulada. */
  private static void conversarPorVoz(TerracoPagina ana, TerracoPagina bruno) {
    tocar(ana, "Join voice");
    assertSoIngles(ana.page());
    tocar(bruno, "Join voice");
    for (TerracoPagina pessoa : List.of(ana, bruno)) {
      assertThat(pessoa.botao("Turn on microphone")).isVisible();
      assertSoIngles(pessoa.page());
    }
    if ("webkit".equals(Navegador.NOME)) {
      return;
    }
    VozPagina vozDeBruno = new VozPagina(bruno);
    new VozPagina(ana).aguardarTransporte();
    vozDeBruno.aguardarTransporte();

    tocar(ana, "Turn on microphone");

    assertThat(ana.botao("Turn off microphone")).isVisible();
    assertSoIngles(ana.page());
    await()
        .atMost(Duration.ofSeconds(20))
        .pollInterval(Duration.ofMillis(400))
        .untilAsserted(() -> {
          EstatisticasDeVoz ouvido = vozDeBruno.estatisticas(Duration.ofMillis(900));
          assertThat(ouvido.segunda().totalAudioEnergy())
              .isGreaterThan(ouvido.primeira().totalAudioEnergy());
        });
  }

  private TerracoPagina comConta(Participantes participantes, String apelido) {
    ContaDeTeste conta = contas.criarAtiva();
    contas.usarIngles(conta.id());
    perfis.definir(conta.id(), apelido, FilaPublicaIT.SO_AMIZADE, Optional.empty());
    return Contas.comConta(emIngles(participantes), conta, raiz());
  }

  private static TerracoPagina emIngles(Participantes participantes) {
    return participantes.novoEmIngles(page -> {});
  }

  private void sairDaFila(TerracoPagina pessoa) {
    pessoa
        .page()
        .request()
        .delete(raiz() + "api/fila", RequestOptions.create().setHeader("X-Duora", "1"))
        .dispose();
  }

  /** Toca no botão quando ele fica disponível: o Playwright não espera o aria-disabled. */
  private static void tocar(TerracoPagina pessoa, String nome) {
    tocar(pessoa.botao(nome));
  }

  private static void tocar(Locator botao) {
    assertThat(botao).not().hasAttribute("aria-disabled", "true");
    botao.click();
  }

  private static void marcar(Page page, String nome) {
    page.getByRole(AriaRole.CHECKBOX, new Page.GetByRoleOptions().setName(nome)).check();
  }

  private static void assertTitulo(TerracoPagina pessoa, String titulo) {
    assertThat(tituloDe(pessoa.page())).hasText(titulo);
    assertSoIngles(pessoa.page());
  }

  private static Locator tituloDe(Page page) {
    return page.getByRole(AriaRole.HEADING, new Page.GetByRoleOptions().setLevel(1));
  }

  private static void assertSoIngles(Page page) {
    assertThat(portuguesEm((String) page.evaluate(TEXTOS_DA_TELA)))
        .as("Português em " + page.url())
        .isEmpty();
  }

  private static List<String> portuguesEm(String texto) {
    return PALAVRA
        .matcher(NAO_SE_TRADUZ.matcher(texto).replaceAll(" "))
        .results()
        .map(achado -> achado.group().toLowerCase(Locale.ROOT))
        .filter(palavra -> ACENTO.matcher(palavra).find() || COMUNS.contains(palavra))
        .distinct()
        .toList();
  }
}
