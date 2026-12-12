import { describe, expect, it, vi } from "vitest";
import { textoDaEsperaTipica, textoDasHorasDePico, textoDaVaga, textoDoTempoNaFila } from "./liquidez";

const { fuso } = vi.hoisted(() => ({ fuso: { atual: "America/Sao_Paulo" } }));
vi.mock("../../fuso", async (importarOriginal) => ({
  ...(await importarOriginal<typeof import("../../fuso")>()),
  fusoDoNavegador: () => fuso.atual,
}));

describe("liquidez", () => {
  it("horasDePicoComTextoExato", () => {
    expect(textoDasHorasDePico([19, 20, 21])).toBe("Horários com mais gente: 19h, 20h e 21h.");
  });

  it("umaHora", () => {
    expect(textoDasHorasDePico([0])).toBe("Horários com mais gente: 0h.");
  });

  it("duasHoras", () => {
    expect(textoDasHorasDePico([1, 13])).toBe("Horários com mais gente: 1h e 13h.");
  });

  it.each([
    // Meia hora a mais, e as três caem no dia seguinte.
    ["Asia/Kolkata", [19, 20, 21], "3h30, 4h30 e 5h30"],
    // O movimento cruza a meia-noite: a lista começa onde ele começa, e não na 0h.
    ["Africa/Johannesburg", [17, 18, 19], "22h, 23h e 0h"],
    ["Pacific/Honolulu", [3, 19, 20], "12h, 13h e 20h"],
  ])("horasDePicoNoFuso %s", (atual, horas, esperado) => {
    fuso.atual = atual;

    expect(textoDasHorasDePico(horas)).toBe(`Horários com mais gente: ${esperado}.`);
    fuso.atual = "America/Sao_Paulo";
  });

  it("semHorasNada", () => {
    expect(textoDasHorasDePico([])).toBeNull();
  });

  it("esperaTipica", () => {
    expect(textoDaEsperaTipica(4)).toBe("Espera típica agora: cerca de 4 min.");
  });

  it("vagaComEstimativa", () => {
    expect(textoDaVaga(3, 9)).toBe(
      "Todos os encontros estão ocupados. Você é a 3ª pessoa na fila. Tempo estimado: cerca de 9 min.",
    );
  });

  it("vagaSemEstimativa", () => {
    expect(textoDaVaga(3, null)).toBe("Todos os encontros estão ocupados. Você é a 3ª pessoa na fila.");
  });

  it("tempoNaFila", () => {
    expect([textoDoTempoNaFila(30), textoDoTempoNaFila(125)]).toEqual([
      "Na fila há menos de 1 min.",
      "Na fila há 2 min.",
    ]);
  });
});
