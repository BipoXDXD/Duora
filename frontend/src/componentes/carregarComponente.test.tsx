import { cleanup, fireEvent, render, screen, waitFor } from "@testing-library/react";
import { afterEach, describe, expect, it, vi } from "vitest";
import { carregarComponente } from "./carregarComponente";

type PropsAlvo = {
  texto: string;
};

function Alvo({ texto }: PropsAlvo) {
  return <span data-testid="alvo">{texto}</span>;
}

const AlvoSobDemandaEstatico = carregarComponente(() => Promise.resolve(Alvo));

afterEach(cleanup);

describe("carregarComponente", () => {
  it("nao dispara importacao enquanto nao for montado", () => {
    const importar = vi.fn(() => Promise.resolve(Alvo));
    carregarComponente(importar);

    render(<div>vazio</div>);

    expect(importar).not.toHaveBeenCalled();
    expect(screen.queryByTestId("alvo")).toBeNull();
  });

  it("carrega uma vez, renderiza componente de funcao e reaproveita cache ao remontar", async () => {
    const importar = vi.fn(() => Promise.resolve(Alvo));
    const AlvoSobDemanda = carregarComponente(importar);

    const { unmount } = render(<AlvoSobDemanda texto="primeiro" />);

    expect(await screen.findByTestId("alvo")).toHaveTextContent("primeiro");
    expect(importar).toHaveBeenCalledTimes(1);

    unmount();

    render(<AlvoSobDemanda texto="reuso" />);
    expect(screen.getByTestId("alvo")).toHaveTextContent("reuso");
    expect(importar).toHaveBeenCalledTimes(1);
  });

  it("mantem referencia estatica em modulo e aceita props atualizadas", async () => {
    const { rerender } = render(<AlvoSobDemandaEstatico texto="inicial" />);

    expect(await screen.findByTestId("alvo")).toHaveTextContent("inicial");

    rerender(<AlvoSobDemandaEstatico texto="atualizado" />);
    expect(screen.getByTestId("alvo")).toHaveTextContent("atualizado");
  });

  it("deduplica chamadas simultaneas enquanto o import esta em voo", async () => {
    let resolver!: (valor: typeof Alvo) => void;
    const importar = vi.fn(
      () =>
        new Promise<typeof Alvo>((resolve) => {
          resolver = resolve;
        }),
    );
    const AlvoSobDemanda = carregarComponente(importar);

    render(
      <>
        <AlvoSobDemanda texto="a" />
        <AlvoSobDemanda texto="b" />
      </>,
    );

    expect(importar).toHaveBeenCalledTimes(1);
    resolver(Alvo);

    await waitFor(() => {
      const nos = screen.getAllByTestId("alvo");
      expect(nos).toHaveLength(2);
      expect(nos[0]).toHaveTextContent("a");
      expect(nos[1]).toHaveTextContent("b");
    });
  });

  it("nao atualiza componente desmontado antes do resolve e reaproveita o cache no proximo mount", async () => {
    let resolver!: (valor: typeof Alvo) => void;
    const consoleErro = vi.spyOn(console, "error").mockImplementation(() => {});
    const importar = vi.fn(
      () =>
        new Promise<typeof Alvo>((resolve) => {
          resolver = resolve;
        }),
    );
    const AlvoSobDemanda = carregarComponente(importar);

    const { unmount } = render(<AlvoSobDemanda texto="antes" />);
    unmount();

    resolver(Alvo);
    await Promise.resolve();
    await Promise.resolve();

    render(<AlvoSobDemanda texto="depois" />);
    expect(screen.getByTestId("alvo")).toHaveTextContent("depois");
    expect(importar).toHaveBeenCalledTimes(1);
    expect(consoleErro).not.toHaveBeenCalled();
    consoleErro.mockRestore();
  });

  it("falha silenciosamente ao rejeitar e permite nova tentativa ao remontar", async () => {
    const importar = vi
      .fn<() => Promise<typeof Alvo>>()
      .mockRejectedValueOnce(new Error("falha de rede"))
      .mockResolvedValueOnce(Alvo);
    const AlvoSobDemanda = carregarComponente(importar);

    const { unmount } = render(<AlvoSobDemanda texto="depois" />);

    await waitFor(() => {
      expect(importar).toHaveBeenCalledTimes(1);
    });
    expect(screen.queryByTestId("alvo")).toBeNull();

    unmount();
    render(<AlvoSobDemanda texto="depois" />);

    expect(await screen.findByTestId("alvo")).toHaveTextContent("depois");
    expect(importar).toHaveBeenCalledTimes(2);
  });

  it("exibe fallback de erro e permite tentar de novo quando aoFalhar e informado", async () => {
    const importar = vi
      .fn<() => Promise<typeof Alvo>>()
      .mockRejectedValueOnce(new Error("offline"))
      .mockResolvedValueOnce(Alvo);
    const AlvoSobDemanda = carregarComponente(importar, {
      aoFalhar: (tentarDeNovo) => (
        <div role="alert">
          <button type="button" onClick={tentarDeNovo}>
            Tentar de novo
          </button>
        </div>
      ),
    });

    render(<AlvoSobDemanda texto="recuperado" />);

    const botao = await screen.findByRole("button", { name: "Tentar de novo" });
    fireEvent.click(botao);

    expect(await screen.findByTestId("alvo")).toHaveTextContent("recuperado");
    expect(importar).toHaveBeenCalledTimes(2);
  });
});
