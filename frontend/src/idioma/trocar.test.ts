import { afterEach, beforeEach, describe, expect, it, vi } from "vitest";
import { EM_VOO, pedidosDe, prepararRespostas, SEM_REDE } from "../teste/respostasFalsas";

const ANONIMO = { status: 204 };
const CONTA = {
  status: 200,
  corpo: { estado: "ATIVA", cadastroConcluido: true, verificada: true, idioma: "pt" },
};
const GRAVAR = "PUT /api/conta/idioma";

// O do jsdom, que o reload falso não deixa alcançar por `location`.
const endereco = location;
const recarregar = vi.fn();
const gravados: string[] = [];

/** Cada carga da página é um módulo novo, com o endereço em que o documento abriu. */
async function abrirPagina(url = "/", protocolo = "http:") {
  history.replaceState(null, "", url);
  vi.resetModules();
  vi.stubGlobal("location", {
    get pathname() {
      return endereco.pathname;
    },
    get search() {
      return endereco.search;
    },
    get hash() {
      return endereco.hash;
    },
    protocol: protocolo,
    reload: recarregar,
  });
  return import("./trocar");
}

/** Guarda o texto de cada cookie gravado; com `guarda` falso o navegador os descarta. */
function observarCookies(guarda = true) {
  const original = Object.getOwnPropertyDescriptor(Document.prototype, "cookie");
  Object.defineProperty(document, "cookie", {
    configurable: true,
    get: () => original?.get?.call(document) as string,
    set: (valor: string) => {
      gravados.push(valor);
      if (guarda) {
        original?.set?.call(document, valor);
      }
    },
  });
}

beforeEach(() => {
  recarregar.mockClear();
  gravados.length = 0;
  observarCookies();
});

afterEach(() => {
  vi.useRealTimers();
  vi.unstubAllGlobals();
  Reflect.deleteProperty(document, "cookie");
  document.cookie = "idioma=; path=/; max-age=0";
  history.replaceState(null, "", "/");
});

describe("trocarIdioma", () => {
  it("sem sessão grava o cookie por um ano e recarrega, sem pedir a troca ao servidor", async () => {
    const pedidos = prepararRespostas({ "GET /api/conta": ANONIMO });
    const { trocarIdioma } = await abrirPagina();

    await trocarIdioma("en");

    expect(gravados).toEqual(["idioma=en; Path=/; Max-Age=31536000; SameSite=Lax"]);
    expect(pedidosDe(pedidos, GRAVAR)).toEqual([]);
    expect(recarregar).toHaveBeenCalledOnce();
  });

  it("em HTTPS o cookie é Secure", async () => {
    prepararRespostas({ "GET /api/conta": ANONIMO });
    const { trocarIdioma } = await abrirPagina("/", "https:");

    await trocarIdioma("en");

    expect(gravados).toEqual(["idioma=en; Path=/; Max-Age=31536000; SameSite=Lax; Secure"]);
  });

  it("com sessão avisa o servidor antes de recarregar", async () => {
    const pedidos = prepararRespostas({ "GET /api/conta": CONTA, [GRAVAR]: { status: 204 } });
    const { trocarIdioma } = await abrirPagina();

    await trocarIdioma("en");

    expect(pedidosDe(pedidos, GRAVAR).map((pedido) => pedido.corpo)).toEqual([{ idioma: "en" }]);
    expect(recarregar).toHaveBeenCalledOnce();
  });

  it.each([
    ["recusa", { "GET /api/conta": CONTA, [GRAVAR]: { status: 500 } }],
    ["fica sem rede", { "GET /api/conta": SEM_REDE }],
  ] as const)("a troca local acontece quando o servidor %s", async (_caso, respostas) => {
    prepararRespostas(respostas);
    const { trocarIdioma } = await abrirPagina();

    await trocarIdioma("en");

    expect(document.cookie).toContain("idioma=en");
    expect(recarregar).toHaveBeenCalledOnce();
  });

  it("não espera mais de 3 s por um servidor que não responde", async () => {
    vi.useFakeTimers();
    prepararRespostas({ "GET /api/conta": EM_VOO });
    const { trocarIdioma } = await abrirPagina();

    const troca = trocarIdioma("en");
    await vi.advanceTimersByTimeAsync(2_999);
    expect(recarregar).not.toHaveBeenCalled();
    await vi.advanceTimersByTimeAsync(1);
    await troca;

    expect(recarregar).toHaveBeenCalledOnce();
  });

  it("devolve ao endereço o convite que a carga tirou da barra", async () => {
    prepararRespostas({ "GET /api/conta": ANONIMO });
    const { trocarIdioma } = await abrirPagina("/?cenario=praia#convite=abc");
    history.replaceState(null, "", "/?cenario=praia");

    await trocarIdioma("en");

    expect(endereco.href).toContain("/?cenario=praia#convite=abc");
  });

  it("o convite que não vale mais não volta", async () => {
    prepararRespostas({ "GET /api/conta": ANONIMO });
    const { esquecerFragmento, trocarIdioma } = await abrirPagina("/#convite=abc");
    history.replaceState(null, "", "/");
    esquecerFragmento();

    await trocarIdioma("en");

    expect(endereco.href).not.toContain("#");
  });

  it("em outra tela o fragmento da carga não volta", async () => {
    prepararRespostas({ "GET /api/conta": ANONIMO });
    const { trocarIdioma } = await abrirPagina("/entrar/confirmar#t=abc");
    history.replaceState(null, "", "/termos");

    await trocarIdioma("en");

    expect(endereco.href).not.toContain("#");
  });
});

// Nos testes o navegador é em português, então a página sem cookie abre em português.
describe("acompanharConta", () => {
  it("o aparelho sem escolha adota o idioma da conta e recarrega uma vez", async () => {
    const primeira = await abrirPagina();
    primeira.acompanharConta("en");
    primeira.acompanharConta("en");
    expect(document.cookie).toContain("idioma=en");
    expect(recarregar).toHaveBeenCalledOnce();

    const depoisDaRecarga = await abrirPagina();
    depoisDaRecarga.acompanharConta("en");
    expect(recarregar).toHaveBeenCalledOnce();
  });

  it("a escolha do aparelho vale mais que a conta", async () => {
    document.cookie = "idioma=pt; path=/";
    gravados.length = 0;
    const { acompanharConta } = await abrirPagina();

    acompanharConta("en");

    expect(gravados).toEqual([]);
    expect(recarregar).not.toHaveBeenCalled();
  });

  it("a conta no idioma da página não muda nada, nem quando ele muda depois em outro aparelho", async () => {
    const { acompanharConta } = await abrirPagina();

    acompanharConta("pt");
    acompanharConta("en");

    expect(gravados).toEqual([]);
    expect(recarregar).not.toHaveBeenCalled();
  });

  it("com os cookies bloqueados não recarrega: a página voltaria igual", async () => {
    observarCookies(false);
    const { acompanharConta } = await abrirPagina();

    acompanharConta("en");

    expect(recarregar).not.toHaveBeenCalled();
  });
});
