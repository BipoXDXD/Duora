// Nasce em inglês, que vai no JS inicial; com a página em português, idioma/inicial.ts escreve por cima os
// textos de textos.pt.ts antes de montar. Leia o texto na hora de usar, nunca no topo do módulo.

import { dominio } from "./textos.en";

export const { APELIDO, TEXTOS, DESPEDIDA } = dominio;
/** Buscado pelo código que vem da API, que pode ser um que o site não conhece. */
export const ERROS: Readonly<Record<string, string>> = dominio.ERROS;

/** As frases que mudam com o cenário; sem cenário, as do terraço. */
export const textosDoLocal = (cenario: string | undefined) =>
  cenario === "praia" ? dominio.DA_PRAIA : dominio.DO_TERRACO;
