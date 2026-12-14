import { render, screen } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { describe, expect, it, vi } from "vitest";
import type { VisaoRevelacaoFoto } from "../dominio/visao";
import { importarEmIngles } from "../teste/emIngles";
import { RevelacaoDaFoto } from "./RevelacaoDaFoto";

const estado = (parcial: Partial<VisaoRevelacaoFoto> = {}): VisaoRevelacaoFoto => ({
  disponivel: true,
  voce: false,
  parceiro: false,
  ativa: false,
  marcoAtingido: false,
  ...parcial,
});

describe("RevelacaoDaFoto", () => {
  it("nao renderiza nada quando disponivel for false ou ausente", () => {
    const { container, rerender } = render(
      <RevelacaoDaFoto revelacaoFoto={null} nomeParceiro="Bruno" aoConsentir={vi.fn()} />,
    );
    expect(container.firstChild).toBeNull();

    rerender(<RevelacaoDaFoto revelacaoFoto={undefined} nomeParceiro="Bruno" aoConsentir={vi.fn()} />);
    expect(container.firstChild).toBeNull();

    rerender(
      <RevelacaoDaFoto revelacaoFoto={estado({ disponivel: false })} nomeParceiro="Bruno" aoConsentir={vi.fn()} />,
    );
    expect(container.firstChild).toBeNull();
  });

  it("estado 1: nenhum pediu mostra explicacao calma e botao Suavizar foto", async () => {
    const usuario = userEvent.setup();
    const aoConsentir = vi.fn();
    render(<RevelacaoDaFoto revelacaoFoto={estado()} nomeParceiro="Bruno" aoConsentir={aoConsentir} />);

    expect(screen.getByRole("region", { name: "Revelação gradual da foto" })).toBeVisible();
    expect(screen.getByText(/os dois aceitarem e colocarem uma peça cada/i)).toBeVisible();
    expect(screen.getByText(/nítida só aparece após a conexão/i)).toBeVisible();

    const botao = screen.getByRole("button", { name: "Suavizar foto" });
    expect(botao).toHaveClass("min-h-[44px]");
    expect(botao.className).toContain("focus-visible:forced-colors:outline-[Highlight]");
    expect(botao.className).not.toContain("focus-visible:outline-none");
    expect(botao.className).not.toContain("has-[");

    await usuario.click(botao);
    expect(aoConsentir).toHaveBeenCalledWith(true);
  });

  it("estado 2: voce pediu mostra status calmo e botao Cancelar", async () => {
    const usuario = userEvent.setup();
    const aoConsentir = vi.fn();
    render(<RevelacaoDaFoto revelacaoFoto={estado({ voce: true })} nomeParceiro="Bruno" aoConsentir={aoConsentir} />);

    const status = screen.getByText("Aguardando Bruno aceitar");
    expect(status).toHaveAttribute("aria-live", "polite");

    await usuario.click(screen.getByRole("button", { name: "Cancelar" }));
    expect(aoConsentir).toHaveBeenCalledWith(false);
  });

  it("estado 3: par propos mostra convite sem pressao e botao Aceitar", async () => {
    const usuario = userEvent.setup();
    const aoConsentir = vi.fn();
    render(
      <RevelacaoDaFoto revelacaoFoto={estado({ parceiro: true })} nomeParceiro="Bruno" aoConsentir={aoConsentir} />,
    );

    const status = screen.getByText("Bruno propôs suavizar a foto");
    expect(status).toHaveAttribute("aria-live", "polite");

    await usuario.click(screen.getByRole("button", { name: "Aceitar" }));
    expect(aoConsentir).toHaveBeenCalledWith(true);
  });

  it("estado 4: ambos aceitaram aguardando marco mostra instrucao e Voltar ao desfoque", async () => {
    const usuario = userEvent.setup();
    const aoConsentir = vi.fn();
    render(
      <RevelacaoDaFoto
        revelacaoFoto={estado({ voce: true, parceiro: true, ativa: true, marcoAtingido: false })}
        nomeParceiro="Bruno"
        aoConsentir={aoConsentir}
      />,
    );

    const status = screen.getByText("Coloquem ao menos uma peça cada para suavizar a foto");
    expect(status).toHaveAttribute("aria-live", "polite");

    await usuario.click(screen.getByRole("button", { name: "Voltar ao desfoque" }));
    expect(aoConsentir).toHaveBeenCalledWith(false);
  });

  it("estado 5: ativa e marco atingido mostra confirmacao e permite revogar em 1 clique", async () => {
    const usuario = userEvent.setup();
    const aoConsentir = vi.fn();
    render(
      <RevelacaoDaFoto
        revelacaoFoto={estado({ voce: true, parceiro: true, ativa: true, marcoAtingido: true })}
        nomeParceiro="Bruno"
        aoConsentir={aoConsentir}
      />,
    );

    const status = screen.getByText("Foto suavizada pelos dois");
    expect(status).toHaveAttribute("aria-live", "polite");

    await usuario.click(screen.getByRole("button", { name: "Voltar ao desfoque" }));
    expect(aoConsentir).toHaveBeenCalledWith(false);
  });

  it("respeita enviando=true sem disparar acao repetida e exibe erro acessivel", async () => {
    const usuario = userEvent.setup();
    const aoConsentir = vi.fn();
    render(
      <RevelacaoDaFoto
        revelacaoFoto={estado()}
        nomeParceiro="Bruno"
        enviando
        erro="Falha temporária."
        aoConsentir={aoConsentir}
      />,
    );

    const botao = screen.getByRole("button", { name: "Suavizar foto" });
    expect(botao).toHaveAttribute("aria-disabled", "true");
    await usuario.click(botao);
    expect(aoConsentir).not.toHaveBeenCalled();

    expect(screen.getByRole("alert")).toHaveTextContent("Falha temporária.");
  });

  it("traduz os 5 estados em ingles", async () => {
    const { RevelacaoDaFoto: RevelacaoEn } = await importarEmIngles(() => import("./RevelacaoDaFoto"));
    const { rerender } = render(<RevelacaoEn revelacaoFoto={estado()} nomeParceiro="Bruno" aoConsentir={vi.fn()} />);
    expect(screen.getByRole("button", { name: "Soften photo" })).toBeVisible();

    rerender(<RevelacaoEn revelacaoFoto={estado({ voce: true })} nomeParceiro="Bruno" aoConsentir={vi.fn()} />);
    expect(screen.getByText("Waiting for Bruno to accept")).toBeVisible();
    expect(screen.getByRole("button", { name: "Cancel" })).toBeVisible();

    rerender(<RevelacaoEn revelacaoFoto={estado({ parceiro: true })} nomeParceiro="Bruno" aoConsentir={vi.fn()} />);
    expect(screen.getByText("Bruno offered to soften the photo")).toBeVisible();
    expect(screen.getByRole("button", { name: "Accept" })).toBeVisible();

    rerender(
      <RevelacaoEn
        revelacaoFoto={estado({ voce: true, parceiro: true, ativa: true, marcoAtingido: false })}
        nomeParceiro="Bruno"
        aoConsentir={vi.fn()}
      />,
    );
    expect(screen.getByText("Place at least one piece each to soften the photo")).toBeVisible();
    expect(screen.getByRole("button", { name: "Return to blur" })).toBeVisible();

    rerender(
      <RevelacaoEn
        revelacaoFoto={estado({ voce: true, parceiro: true, ativa: true, marcoAtingido: true })}
        nomeParceiro="Bruno"
        aoConsentir={vi.fn()}
      />,
    );
    expect(screen.getByText("Photo softened by both")).toBeVisible();
    expect(screen.getByRole("button", { name: "Return to blur" })).toBeVisible();
  });
});
