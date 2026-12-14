import { render, screen } from "@testing-library/react";
import { describe, expect, it, vi } from "vitest";
import type { Parceiro, Visao } from "../dominio/visao";
import { CabecalhoDoEncontro } from "./CabecalhoDoEncontro";

const BIA: Parceiro = { assento: "B", nome: "Bia", conectado: true, fotoBorradaUrl: null };

function renderizar(parceiro: Parceiro) {
  const visao: Visao = {
    fase: "MONTANDO",
    versao: 1,
    voce: { assento: "A", nome: "Ana" },
    parceiro,
    convite: null,
    pecas: [],
    prontos: { voce: false, parceiro: false },
    confirmacao: { podeConfirmar: false, faltam: 2 },
    sinal: null,
    resultado: null,
    ajuste: null,
    abertura: null,
    conviteDaSala: "hash-sala",
    encontro: { id: "enc-1", terminaEm: null, avisoFinal: false, pedidoDeEncerrar: null },
  };
  render(
    <CabecalhoDoEncontro
      visao={visao}
      aoSair={vi.fn()}
      aoDenunciar={vi.fn()}
      aoBloquear={vi.fn()}
      aoAvisar={vi.fn()}
    />,
  );
}

describe("CabecalhoDoEncontro", () => {
  it("diz o idioma em comum, menos no celular, para não empurrar o cronômetro", () => {
    renderizar({ ...BIA, idiomasFalados: ["EN", "PT"], idiomasEmComum: ["EN"] });

    expect(screen.getByText("Vocês falam inglês.")).toHaveClass("celular:hidden", "celular-deitado:hidden");
  });

  it("sem idioma em comum (convite privado), diz o que a pessoa fala", () => {
    renderizar({ ...BIA, idiomasFalados: ["PT"], idiomasEmComum: [] });

    expect(screen.getByText("Fala português.")).toBeInTheDocument();
  });

  it("servidor anterior, sem os idiomas: só o nome", () => {
    renderizar(BIA);

    expect(screen.getByText("Bia")).toBeInTheDocument();
    expect(screen.queryByText(/fala/i)).not.toBeInTheDocument();
  });

  it("exibe foto suavemente revelada sem remover nome nem cronometro", () => {
    const suave = "/api/fotos/0193f1c2-7a4b-7c3d-8e5f-0a1b2c3d4e5f/suave";
    const borrada = "/api/fotos/0193f1c2-7a4b-7c3d-8e5f-0a1b2c3d4e5f/borrada";
    renderizar({ ...BIA, fotoBorradaUrl: borrada, fotoSuaveUrl: suave });

    expect(screen.getByRole("img", { name: "Foto suavemente revelada de Bia" })).toHaveAttribute("src", suave);
    expect(screen.getByText("Bia")).toBeInTheDocument();
  });
});
