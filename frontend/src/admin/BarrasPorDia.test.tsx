import { render, screen } from "@testing-library/react";
import { describe, expect, it } from "vitest";
import { BarrasPorDia } from "./BarrasPorDia";

describe("BarrasPorDia", () => {
  it("mantemFocoVisivelEAltoContrasteEmForcedColors", () => {
    const { container } = render(
      <BarrasPorDia
        diaHoje="2026-12-06"
        linhas={[
          { dia: "2026-12-05", valores: { encontros_concluidos: 4 } },
          { dia: "2026-12-06", valores: { encontros_concluidos: 2 } },
        ]}
      />,
    );

    const secao = container.querySelector("section[aria-labelledby='titulo-grafico-metricas']");
    expect(secao?.className).toContain("min-w-0");
    expect(secao?.className).toContain("forced-colors:border-[CanvasText]");

    const botaoAtivo = screen.getByRole("button", { name: "Encontros concluídos" });
    expect(botaoAtivo).toHaveAttribute("aria-pressed", "true");
    expect(botaoAtivo.className).toContain("forced-colors:bg-[Highlight]");

    const regiao = screen.getByRole("region", { name: /Gráfico de barras de Encontros concluídos/i });
    expect(regiao.className).not.toContain("focus-visible:outline-none");
    expect(regiao.className).toContain("focus-visible:[outline:2px_solid_transparent]");
    expect(regiao.className).toContain("focus-visible:forced-colors:outline-[Highlight]");
  });
});
