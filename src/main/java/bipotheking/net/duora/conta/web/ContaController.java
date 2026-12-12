package bipotheking.net.duora.conta.web;

import bipotheking.net.duora.conta.CodigoIdioma;
import bipotheking.net.duora.conta.ConsultaDeContas;
import bipotheking.net.duora.conta.ContaAtual;
import bipotheking.net.duora.conta.ContaId;
import bipotheking.net.duora.conta.ContaIndisponivel;
import bipotheking.net.duora.conta.ContaResumo;
import bipotheking.net.duora.conta.EstadoConta;
import bipotheking.net.duora.conta.IdiomaDaConta;
import bipotheking.net.duora.conta.SessaoAtiva;
import bipotheking.net.duora.conta.Sessoes;
import bipotheking.net.duora.conta.dominio.RepositorioDeContas;
import bipotheking.net.duora.nucleo.Idioma;
import bipotheking.net.duora.web.LimiteDeTaxa;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.util.Optional;
import org.jspecify.annotations.Nullable;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** A conta da sessão, como o front a vê, a troca do idioma dela e o logout. */
@RestController
@RequestMapping("/api/conta")
class ContaController {

  private static final String LIMITE_DO_IDIOMA = "idioma-conta";

  private final SessaoDaRequisicao sessaoDaRequisicao;
  private final CookieSessao cookie;
  private final Sessoes sessoes;
  private final ConsultaDeContas contas;
  private final ContaIndisponivel contaIndisponivel;
  private final IdiomaDaConta idiomas;
  private final RepositorioDeContas repositorio;
  private final LimiteDeTaxa limiteDeTaxa;

  ContaController(
      SessaoDaRequisicao sessaoDaRequisicao,
      CookieSessao cookie,
      Sessoes sessoes,
      ConsultaDeContas contas,
      ContaIndisponivel contaIndisponivel,
      IdiomaDaConta idiomas,
      RepositorioDeContas repositorio,
      LimiteDeTaxa limiteDeTaxa) {
    this.sessaoDaRequisicao = sessaoDaRequisicao;
    this.cookie = cookie;
    this.sessoes = sessoes;
    this.contas = contas;
    this.contaIndisponivel = contaIndisponivel;
    this.idiomas = idiomas;
    this.repositorio = repositorio;
    this.limiteDeTaxa = limiteDeTaxa;
  }

  /** O que o front lê da conta: exatamente estes quatro campos. */
  record EstadoDaConta(
      EstadoConta estado, boolean cadastroConcluido, boolean verificada, String idioma) {}

  record PedidoDeIdiomaJson(@Nullable String idioma) {}

  /**
   * Rota pública com sessão opcional: o terraço a chama a cada carga, então anônimo recebe 204, não
   * erro. Conta indisponível recebe 403; nunca 401.
   */
  @GetMapping
  ResponseEntity<EstadoDaConta> consultar(
      HttpServletRequest request, HttpServletResponse response) {
    Optional<SessaoAtiva> sessao = sessaoDaRequisicao.ler(request, response);
    if (sessao.isEmpty()) {
      return ResponseEntity.noContent().build();
    }
    EstadoConta estado = sessao.get().estado();
    if (!estado.disponivel()) {
      throw contaIndisponivel.erro(sessao.get().conta(), estado);
    }
    ContaId conta = sessao.get().conta();
    boolean verificada = contas.porId(conta).map(ContaResumo::verificada).orElse(false);
    return ResponseEntity.ok(
        new EstadoDaConta(
            estado, estado.cadastroConcluido(), verificada, idiomas.de(conta).codigo()));
  }

  /** O idioma dos e-mails e avisos. O do site fica no cookie, que a própria página grava. */
  @PutMapping("/idioma")
  ResponseEntity<Void> trocarIdioma(
      @ContaAtual(cadastroConcluido = false) ContaId conta, @RequestBody PedidoDeIdiomaJson corpo) {
    Idioma idioma =
        Idioma.deCodigo(corpo.idioma()).orElseThrow(CodigoIdioma.IDIOMA_INVALIDO::erro);
    limiteDeTaxa.consumir(LIMITE_DO_IDIOMA, conta.toString());
    repositorio.trocarIdioma(conta, idioma);
    return ResponseEntity.noContent().build();
  }

  /**
   * Apaga a sessão e o cookie. O {@code setHeader} substitui um cookie que a renovação acabou de
   * reemitir nesta mesma requisição.
   */
  @PostMapping("/sair")
  ResponseEntity<Void> sair(
      @ContaAtual(cadastroConcluido = false) ContaId conta,
      HttpServletRequest request,
      HttpServletResponse response) {
    cookie.ler(request).ifPresent(token -> sessoes.sair(conta, token));
    response.setHeader(HttpHeaders.SET_COOKIE, cookie.expirar());
    return ResponseEntity.noContent().build();
  }
}
