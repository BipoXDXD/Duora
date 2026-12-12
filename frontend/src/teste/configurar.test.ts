import { expect, test } from "vitest";
import { importarEmIngles } from "./emIngles";

test("o navegador dos testes está em português", () => {
  expect(navigator.languages).toEqual(["pt-BR"]);
  expect(navigator.language).toBe("pt-BR");
});

test("sem cookie, a página dos testes sai em português", async () => {
  const { idiomaDaPagina } = await import("../idioma/idioma");

  expect(idiomaDaPagina).toBe("pt");
});

test("o cookie do teste em inglês vence o navegador em português", async () => {
  const { idiomaDaPagina } = await importarEmIngles(() => import("../idioma/idioma"));

  expect(navigator.languages).toEqual(["pt-BR"]);
  expect(idiomaDaPagina).toBe("en");
});
