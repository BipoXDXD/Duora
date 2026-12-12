import { afterEach, describe, expect, it, vi } from "vitest";
import indexHtml from "../index.html?raw";
import { importarEmIngles, importarEmPortugues, portuguesEm } from "./teste/emIngles";
import { textosVisiveis } from "./teste/textosVisiveis";

/** Põe o index.html na página, como o navegador antes do JS. */
function abrirIndex() {
  const estatico = new DOMParser().parseFromString(indexHtml, "text/html");
  document.title = estatico.title;
  document.documentElement.lang = estatico.documentElement.lang;
  document.body.innerHTML = estatico.body.innerHTML;
}

afterEach(() => {
  document.body.replaceChildren();
  document.title = "";
  document.documentElement.lang = "";
  history.pushState(null, "", "/");
  vi.restoreAllMocks();
});

describe("o index.html, antes do JS", () => {
  it("é todo em inglês, com a prévia do link", () => {
    const estatico = new DOMParser().parseFromString(indexHtml, "text/html");
    const conteudo = (seletor: string) => estatico.querySelector(seletor)?.getAttribute("content");

    expect(estatico.documentElement.lang).toBe("en-US");
    expect(estatico.querySelector("h1")?.textContent.trim()).toBe(estatico.title);
    expect(conteudo('meta[name="description"]')).toBe(conteudo('meta[property="og:description"]'));
    expect(conteudo('meta[property="og:title"]')).toBe("Duora");
    expect(conteudo('meta[property="og:url"]')).toBe("https://meetduora.com/");
    expect(conteudo('meta[property="og:image"]')).toMatch(/^https:\/\/meetduora\.com\/assets\//);
    expect(conteudo('meta[name="twitter:card"]')).toBe("summary_large_image");
    const textos = [
      ...Array.from(estatico.querySelectorAll("meta[content]"), (meta) => meta.getAttribute("content") ?? ""),
      estatico.title,
      estatico.body.textContent,
    ].filter((texto) => !texto.startsWith("https://"));
    expect(portuguesEm(textos.join("\n"))).toEqual([]);
  });
});

describe("primeira pintura", () => {
  it("em inglês, fica como o index.html", async () => {
    const { escreverEsqueleto } = await importarEmIngles(() => import("./esqueleto"));
    abrirIndex();

    escreverEsqueleto(document);

    expect(document.documentElement.lang).toBe("en-US");
    expect(document.title).toBe("Before the first star");
    expect(document.querySelector("h1")?.textContent).toBe("Before the first star");
    expect(portuguesEm(textosVisiveis().join("\n"))).toEqual([]);
  });

  it("em português, troca o esqueleto, o título da aba e o idioma da página", async () => {
    const { escreverEsqueleto } = await importarEmPortugues(() => import("./esqueleto"));
    abrirIndex();

    escreverEsqueleto(document);

    expect(document.documentElement.lang).toBe("pt-BR");
    expect(document.title).toBe("Antes da primeira estrela");
    expect(document.querySelector("h1")?.textContent).toBe("Antes da primeira estrela");
  });

  it("o aviso da casca que não carregou, em inglês", async () => {
    const { despachar } = await importarEmIngles(() => import("./despachar"));
    vi.spyOn(console, "error").mockImplementation(() => undefined);
    const raiz = document.createElement("div");
    document.body.append(raiz);

    history.pushState(null, "", "/conta");

    despachar(location, history, raiz, {
      iniciarEncontro: vi.fn(),
      iniciarTerraco: vi.fn(),
      carregarCasca: () => Promise.reject(new TypeError("chunk")),
    });

    await vi.waitFor(() => {
      expect(raiz.querySelector('[role="alert"]')?.textContent).toBe(
        "This page didn't load. Check your connection and reload.",
      );
    });
  });
});
