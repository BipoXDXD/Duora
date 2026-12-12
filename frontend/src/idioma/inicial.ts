// Os catálogos do JS inicial, que tem teto de tamanho (TamanhoDoJsInicialTest). O inglês, padrão do site,
// vai nele; o português é um chunk à parte, aplicado por cima antes de a página montar. Por isso, um módulo
// do JS inicial lê o texto na hora de usar, nunca no topo do arquivo. Catálogo de tela sob demanda usa emIdioma.

import { cena } from "../cena/textos.en";
import { componentes } from "../componentes/textos.en";
import { dominio } from "../dominio/textos.en";
import { encontro } from "../encontro/textos.en";
import { sessao } from "../sessao/textos.en";
import { idiomaDaPagina, voltarAoPadrao } from "./idioma";

type Grupos = Record<string, object>;

/** Texto faltando ou sobrando em inglês não compila: cada textos.en.ts tem o tipo do português. */
const CATALOGOS: Record<keyof typeof import("./inicial.pt"), Grupos> = {
  cena,
  componentes,
  dominio,
  encontro,
  sessao,
};

/** Põe os catálogos do JS inicial no idioma da página. O main.tsx espera isto antes de montar. */
export async function aplicarIdioma(): Promise<void> {
  if (idiomaDaPagina !== "pt") {
    return;
  }
  try {
    const portugues: Record<string, Grupos> = { ...(await import("./inicial.pt")) };
    for (const [parte, grupos] of Object.entries(CATALOGOS)) {
      for (const [grupo, textos] of Object.entries(grupos)) {
        Object.assign(textos, portugues[parte]?.[grupo]);
      }
    }
  } catch (erro) {
    // Página em inglês serve melhor que página em branco.
    voltarAoPadrao();
    console.warn("Os textos em português não carregaram:", erro);
  }
}
