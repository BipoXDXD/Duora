import { describe, expect, it } from "vitest";
import { importarEmIngles } from "../teste/emIngles";
import { textoDosIdiomas } from "./idiomasDaPessoa";

describe("textoDosIdiomas", () => {
  it("com idioma em comum, diz o que os dois falam", () => {
    expect(textoDosIdiomas(["EN", "PT"], ["EN"])).toBe("Vocês dois falam inglês.");
    expect(textoDosIdiomas(["EN", "PT"], ["EN", "PT"])).toBe("Vocês dois falam inglês e português.");
  });

  it("sem idioma em comum, diz o que a pessoa fala", () => {
    expect(textoDosIdiomas(["PT"], [])).toBe("Fala português.");
    expect(textoDosIdiomas(["EN", "PT"], undefined)).toBe("Fala inglês e português.");
  });

  it("sem os idiomas (servidor anterior), não diz nada", () => {
    expect(textoDosIdiomas(undefined, undefined)).toBeNull();
    expect(textoDosIdiomas([], [])).toBeNull();
  });

  it("em inglês", async () => {
    const emIngles = await importarEmIngles(() => import("./idiomasDaPessoa"));

    expect(emIngles.textoDosIdiomas(["EN"], ["EN"])).toBe("You both speak English.");
    expect(emIngles.textoDosIdiomas(["EN", "PT"], ["EN", "PT"])).toBe("You both speak English and Portuguese.");
    expect(emIngles.textoDosIdiomas(["PT"], [])).toBe("Speaks Portuguese.");
  });
});
