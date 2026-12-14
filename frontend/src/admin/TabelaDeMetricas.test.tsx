import { render, screen } from "@testing-library/react";
import { describe, expect, it } from "vitest";
import { TabelaDeMetricas } from "./TabelaDeMetricas";

describe("TabelaDeMetricas", () => {
  it("wrapperRolavelAcessivelPorTecladoESemOverflowNoMobile", () => {
    const { container } = render(
      <TabelaDeMetricas
        dias={[
          {
            dia: "2026-12-05",
            valores: { encontros_concluidos: 4, contas_novas: 2 },
          },
        ]}
        hoje={{
          dia: "2026-12-06",
          valores: { encontros_concluidos: 3, contas_novas: 1 },
        }}
        totais={{ encontros_concluidos: 7, contas_novas: 3 }}
      />,
    );

    const secao = container.querySelector("section[aria-labelledby='titulo-tabela-metricas']");
    expect(secao?.className).toContain("min-w-0");

    const regiao = screen.getByRole("region", { name: "Tabela rolável de detalhamento diário e taxas" });
    expect(regiao).toHaveAttribute("tabindex", "0");
    expect(regiao.className).toContain("overflow-x-auto");
    expect(regiao.className).toContain("min-w-0");
    expect(regiao.className).toContain("forced-colors:border-[CanvasText]");
    expect(regiao.className).not.toContain("focus-visible:outline-none");
    expect(regiao.className).toContain("focus-visible:[outline:2px_solid_transparent]");
    expect(regiao.className).toContain("focus-visible:forced-colors:outline-[Highlight]");

    const linhaHoje = screen.getByRole("row", { name: /Hoje/i });
    expect(linhaHoje.className).toContain("forced-colors:border-[Highlight]");
  });
});
