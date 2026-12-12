import { afterEach, describe, expect, it, vi } from "vitest";
import { deSaoPauloPara, fusoDoNavegador } from "./fuso";

afterEach(() => {
  vi.restoreAllMocks();
});

describe("fusoDoNavegador", () => {
  it("é o fuso IANA do navegador", () => {
    vi.spyOn(Intl.DateTimeFormat.prototype, "resolvedOptions").mockReturnValue({
      timeZone: "Asia/Kolkata",
    } as Intl.ResolvedDateTimeFormatOptions);

    expect(fusoDoNavegador()).toBe("Asia/Kolkata");
  });
});

describe("deSaoPauloPara", () => {
  const INVERNO = new Date("2026-01-15T12:00:00Z");
  const VERAO = new Date("2026-07-15T12:00:00Z");

  it.each([
    ["America/Sao_Paulo", INVERNO, 19, [19, 0]],
    // Meia hora, e já é o dia seguinte.
    ["Asia/Kolkata", INVERNO, 19, [3, 30]],
    ["Asia/Kathmandu", INVERNO, 19, [3, 45]],
    ["Asia/Kolkata", INVERNO, 0, [8, 30]],
    // Para trás, ainda é o dia anterior.
    ["America/Los_Angeles", INVERNO, 2, [21, 0]],
    // Horário de verão: a diferença é a de agora.
    ["America/New_York", INVERNO, 19, [17, 0]],
    ["America/New_York", VERAO, 19, [18, 0]],
    ["Pacific/Auckland", INVERNO, 19, [11, 0]],
    ["Pacific/Auckland", VERAO, 19, [10, 0]],
  ])("%s em %o: %i h vira %j", (fuso, agora, hora, [horas, minutos]) => {
    expect(deSaoPauloPara(fuso, hora, agora)).toEqual((horas ?? 0) * 60 + (minutos ?? 0));
  });

  it("fuso que o navegador não conhece fica no de São Paulo", () => {
    expect(deSaoPauloPara("Marte/Olympus", 19, INVERNO)).toBe(19 * 60);
  });
});
