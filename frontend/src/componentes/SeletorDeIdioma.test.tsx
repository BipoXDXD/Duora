import { act, render, screen } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { afterEach, describe, expect, it, vi } from "vitest";
import { trocarIdioma } from "../idioma/trocar";
import { importarEmIngles } from "../teste/emIngles";
import { SeletorDeIdioma } from "./SeletorDeIdioma";

vi.mock("../idioma/trocar", () => ({ trocarIdioma: vi.fn() }));

afterEach(() => {
  vi.mocked(trocarIdioma).mockReset();
});

describe("SeletorDeIdioma", () => {
  it("mostra os dois idiomas, cada um no próprio idioma, com o atual marcado", () => {
    render(<SeletorDeIdioma />);

    const seletor = screen.getByRole("navigation", { name: "Idioma" });
    expect(seletor).toHaveTextContent("EnglishPortuguês");
    expect(screen.getByText("Português")).toHaveAttribute("aria-current", "true");
    expect(screen.getByText("Português")).toHaveAttribute("lang", "pt");
    expect(screen.getByRole("button", { name: "English" })).toHaveAttribute("lang", "en");
    expect(screen.getByRole("button", { name: "English" })).not.toHaveAttribute("aria-current");
    expect(screen.queryByRole("button", { name: "Português" })).not.toBeInTheDocument();
  });

  it("em inglês, o atual é English e o outro é o botão", async () => {
    const { SeletorDeIdioma: EmIngles } = await importarEmIngles(() => import("./SeletorDeIdioma"));

    render(<EmIngles />);

    expect(screen.getByRole("navigation", { name: "Language" })).toHaveTextContent("EnglishPortuguês");
    expect(screen.getByText("English")).toHaveAttribute("aria-current", "true");
    expect(screen.getByRole("button", { name: "Português" })).toBeInTheDocument();
  });

  it("ao trocar, avisa antes, fica em espera e não troca de novo", async () => {
    const ordem: string[] = [];
    vi.mocked(trocarIdioma).mockImplementation((idioma) => {
      ordem.push(idioma);
      return new Promise(() => undefined);
    });
    render(<SeletorDeIdioma antesDeTrocar={() => ordem.push("antes")} />);
    const botao = screen.getByRole("button", { name: "English" });

    await userEvent.click(botao);
    await userEvent.click(botao);

    expect(ordem).toEqual(["antes", "en"]);
    expect(botao).toHaveAttribute("aria-disabled", "true");
  });

  it("se a pessoa desistir de recarregar, o botão volta a valer", async () => {
    vi.mocked(trocarIdioma).mockResolvedValue(undefined);
    render(<SeletorDeIdioma />);
    const botao = screen.getByRole("button", { name: "English" });

    await userEvent.click(botao);

    expect(botao).not.toHaveAttribute("aria-disabled");
  });

  it("se a troca falhar, o botão volta a valer", async () => {
    let falhar = (_erro: Error): void => undefined;
    vi.mocked(trocarIdioma).mockReturnValue(
      new Promise((_resolver, rejeitar) => {
        falhar = rejeitar;
      }),
    );
    render(<SeletorDeIdioma />);
    const botao = screen.getByRole("button", { name: "English" });
    await userEvent.click(botao);

    await act(async () => {
      falhar(new Error("sem rede"));
      await Promise.resolve();
    });

    expect(botao).not.toHaveAttribute("aria-disabled");
  });
});
