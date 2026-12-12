import { afterEach, describe, expect, it, vi } from "vitest";
import { importarEmIngles, importarEmPortugues } from "../teste/emIngles";

afterEach(() => {
  vi.doUnmock("./inicial.pt");
  vi.restoreAllMocks();
});

const importar = () => import("../componentes/textos");

describe("catálogo inicial", () => {
  it("em inglês não busca o português", async () => {
    const buscou = vi.fn();
    vi.doMock("./inicial.pt", () => {
      buscou();
      return {};
    });
    const { RODAPE } = await importarEmIngles(importar);
    expect(RODAPE.termos).toBe("Terms of Use");
    expect(buscou).not.toHaveBeenCalled();
  });

  it("em português troca os textos de quem já importou o catálogo", async () => {
    const { RODAPE } = await importarEmPortugues(importar);
    expect(RODAPE.termos).toBe("Termos de uso");
  });

  it("sem o arquivo do português a página abre inteira em inglês", async () => {
    const aviso = vi.spyOn(console, "warn").mockImplementation(() => undefined);
    vi.doMock("./inicial.pt", () => {
      throw new Error("sem rede");
    });
    const { RODAPE } = await importarEmPortugues(importar);
    const idioma = await import("./idioma");

    expect(RODAPE.termos).toBe("Terms of Use");
    expect(idioma.idiomaDaPagina).toBe("en");
    expect(idioma.emIdioma({ pt: { sair: "Sair" }, en: { sair: "Leave" } }).sair).toBe("Leave");
    expect(aviso).toHaveBeenCalledOnce();
  });
});
