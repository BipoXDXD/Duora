import { QueryClient, QueryClientProvider } from "@tanstack/react-query";
import { act, render, screen } from "@testing-library/react";
import { createMemoryRouter, RouterProvider } from "react-router";
import { afterEach, beforeEach, describe, expect, it, vi } from "vitest";
import type { Conta } from "../api/estadoDaConta";
import type { Canal } from "../eventos/canal";
import { acompanharConta } from "../idioma/trocar";
import { renovarAvisos } from "../notificacao/avisos";
import { LayoutDeConta } from "./LayoutDeConta";
import { ContaIndisponivelRota } from "./RotasDeContaIndisponivel";

vi.mock("../notificacao/avisos", () => ({ renovarAvisos: vi.fn() }));
vi.mock("../idioma/trocar", () => ({ acompanharConta: vi.fn() }));

const ATIVA: Conta = { estado: "ATIVA", cadastroConcluido: true, verificada: false };
const AGUARDANDO: Conta = { estado: "AGUARDANDO_VERIFICACAO", cadastroConcluido: false, verificada: false };

beforeEach(() => {
  vi.mocked(renovarAvisos).mockResolvedValue(undefined);
  // O rodapé lê o contato das versões legais; aqui ela nunca responde.
  vi.stubGlobal(
    "fetch",
    vi.fn(() => new Promise<Response>(() => undefined)),
  );
});

afterEach(() => {
  vi.mocked(renovarAvisos).mockReset();
  vi.mocked(acompanharConta).mockReset();
  vi.unstubAllGlobals();
  sessionStorage.clear();
});

function canalFalso() {
  const assinantes = new Map<string, Set<(dados: unknown) => void>>();
  const encerrar = vi.fn();
  const canal: Canal = {
    assinar: (nome, fn) => {
      const conjunto = assinantes.get(nome) ?? new Set();
      conjunto.add(fn as (dados: unknown) => void);
      assinantes.set(nome, conjunto);
      return () => {
        conjunto.delete(fn as (dados: unknown) => void);
      };
    },
    aoReconectar: () => () => undefined,
    aoMudarEstado: () => () => undefined,
    estado: () => "conectado",
    retomar: () => undefined,
    encerrar,
  };
  return {
    canal,
    encerrar,
    emitir: (nome: string, dados: unknown) => {
      for (const fn of [...(assinantes.get(nome) ?? [])]) {
        fn(dados);
      }
    },
  };
}

function renderizar(conta: Conta | null, canalEventos?: Canal, endereco = "/conta") {
  const cliente = new QueryClient({ defaultOptions: { queries: { retry: false } } });
  if (conta !== null) {
    cliente.setQueryData(["conta"], conta);
  }
  const roteador = createMemoryRouter(
    [
      {
        path: "/",
        element: <LayoutDeConta canalEventos={canalEventos} />,
        children: [
          { path: "conta", element: <h1>Minha conta</h1> },
          { path: "perfil", element: <h1>Meu perfil</h1> },
          { path: "entrar/confirmar", element: <h1>Confirmar</h1> },
          { path: "convite", element: <h1>Convite</h1> },
          { path: "conta/indisponivel", Component: ContaIndisponivelRota },
        ],
      },
    ],
    { initialEntries: [endereco] },
  );
  render(
    <QueryClientProvider client={cliente}>
      <RouterProvider router={roteador} />
    </QueryClientProvider>,
  );
  return { cliente, roteador };
}

describe("LayoutDeConta", () => {
  it("acompanhaOIdiomaDaConta", async () => {
    renderizar({ ...ATIVA, idioma: "en" });
    await screen.findByRole("heading", { name: "Minha conta" });

    expect(acompanharConta).toHaveBeenCalledWith("en");
  });

  // A recarga perderia o link de entrada já gasto ou o convite já tirado do aparelho.
  it.each(["/entrar/confirmar", "/convite"])("em %s só acompanha depois de sair da tela", async (endereco) => {
    const { roteador } = renderizar({ ...ATIVA, idioma: "en" }, undefined, endereco);
    await screen.findByRole("heading");
    expect(acompanharConta).not.toHaveBeenCalled();

    await act(() => roteador.navigate("/perfil"));

    expect(acompanharConta).toHaveBeenCalledWith("en");
  });

  it("servidorDaVersaoAnteriorNaoMandaOIdioma", async () => {
    renderizar(ATIVA);
    await screen.findByRole("heading", { name: "Minha conta" });

    expect(acompanharConta).not.toHaveBeenCalled();
  });

  it("contaAtivaRenovaOsAvisosUmaVezPorCarga", async () => {
    const { roteador } = renderizar(ATIVA);
    await screen.findByRole("heading", { name: "Minha conta" });

    await act(() => roteador.navigate("/perfil"));
    await screen.findByRole("heading", { name: "Meu perfil" });

    expect(renovarAvisos).toHaveBeenCalledOnce();
    expect(renovarAvisos).toHaveBeenCalledWith(ATIVA);
  });

  it("contaQueNaoEstaAtivaNaoRenova", async () => {
    renderizar(AGUARDANDO);
    await screen.findByRole("heading", { name: "Minha conta" });

    expect(renovarAvisos).not.toHaveBeenCalled();
  });

  it("contaQueFicaAtivaDepoisRenova", async () => {
    const { cliente } = renderizar(null);
    await screen.findByRole("heading", { name: "Minha conta" });
    expect(renovarAvisos).not.toHaveBeenCalled();

    act(() => {
      cliente.setQueryData(["conta"], ATIVA);
    });

    await vi.waitFor(() => {
      expect(renovarAvisos).toHaveBeenCalledOnce();
    });
  });

  it("eventoModeracaoContaFechaCanalENavegaParaContaIndisponivel", async () => {
    const falso = canalFalso();
    const { cliente, roteador } = renderizar(ATIVA, falso.canal);
    await screen.findByRole("heading", { name: "Minha conta" });

    act(() => {
      falso.emitir("moderacao.conta", { situacao: "BANIDA", motivo: "Spam ou tentativa de golpe." });
    });

    expect(falso.encerrar).toHaveBeenCalledOnce();
    expect(await screen.findByRole("heading", { level: 1, name: "Conta indisponível" })).toBeInTheDocument();
    expect(screen.getByText("Sua conta foi encerrada por violar os termos de uso.")).toBeInTheDocument();
    expect(screen.getByText("Motivo: Spam ou tentativa de golpe.")).toBeInTheDocument();
    expect(roteador.state.location.pathname).toBe("/conta/indisponivel");
    expect(cliente.getQueryData(["conta"])).toBeUndefined();
  });
});
