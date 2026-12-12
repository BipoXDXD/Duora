// Os idiomas que alguém fala, em frase. Só as telas carregadas sob demanda usam.

import type { IdiomaFalado } from "../api/perfil";
import { idiomaDaPagina, localeDe } from "../idioma/idioma";
import { IDIOMAS_DA_PESSOA } from "./textosDaCasca";

export interface IdiomasDaPessoa {
  /** Ausentes quando quem responde é o servidor da versão anterior. */
  idiomasFalados?: readonly IdiomaFalado[];
  idiomasEmComum?: readonly IdiomaFalado[];
}

/** "inglês e português" ou, na disjunção, "inglês ou português". */
export function listarIdiomas(idiomas: readonly IdiomaFalado[], tipo: "conjunction" | "disjunction"): string {
  const nomes = idiomas.map((idioma) => IDIOMAS_DA_PESSOA.nomes[idioma]);
  return new Intl.ListFormat(localeDe(idiomaDaPagina), { type: tipo }).format(nomes);
}

/** O que você e a outra pessoa falam ou, sem idioma em comum, o que ela fala; null sem saber. */
export function textoDosIdiomas(
  falados: IdiomasDaPessoa["idiomasFalados"] = [],
  emComum: IdiomasDaPessoa["idiomasEmComum"] = [],
): string | null {
  if (emComum.length > 0) {
    return IDIOMAS_DA_PESSOA.emComum(listarIdiomas(emComum, "conjunction"));
  }
  return falados.length > 0 ? IDIOMAS_DA_PESSOA.fala(listarIdiomas(falados, "conjunction")) : null;
}
