// O idioma da página: português ou inglês, resolvido uma vez por carga. A mesma regra vale no servidor
// (IdiomaDoPedido), e os dois passam pela mesma tabela de casos. Trocar de idioma recarrega a página,
// então os textos podem ser constantes de módulo.

import { escolherTextos, type Catalogos, type Idioma, type MesmaForma } from "./catalogo";

export { escolherTextos, type Idioma } from "./catalogo";

const PADRAO: Idioma = "en";

export const NOME_DO_COOKIE = "idioma";

export function ehIdioma(valor: unknown): valor is Idioma {
  return valor === "en" || valor === "pt";
}

/** A escolha guardada neste aparelho: vale o primeiro cookie `idioma`; ausente ou desconhecido dá null. */
export function idiomaEscolhido(cookies: string): Idioma | null {
  const valor = cookies
    .split(";")
    .map((cookie) => cookie.trim())
    .find((cookie) => cookie.startsWith(`${NOME_DO_COOKIE}=`))
    ?.slice(NOME_DO_COOKIE.length + 1);
  return ehIdioma(valor) ? valor : null;
}

/** A escolha do aparelho; sem ela, o primeiro entre português e inglês em `preferidos`; sem nenhum, inglês. */
export function escolherIdioma(cookies: string, preferidos: readonly string[]): Idioma {
  return (
    idiomaEscolhido(cookies) ??
    preferidos.map((preferido) => preferido.split("-")[0]?.toLowerCase()).find(ehIdioma) ??
    PADRAO
  );
}

/** Só muda em voltarAoPadrao, antes de a página montar. Os testes do build rodam sem DOM. */
export let idiomaDaPagina: Idioma =
  typeof document === "undefined" ? PADRAO : escolherIdioma(document.cookie, navigator.languages);

/**
 * Sem os textos em português do JS inicial, a página inteira segue em inglês: metade em cada idioma leria
 * pior, e o leitor de tela usaria a voz errada.
 */
export function voltarAoPadrao(): void {
  idiomaDaPagina = PADRAO;
}

/** O locale das datas e números e do `<html lang>`. */
export function localeDe(idioma: Idioma): "pt-BR" | "en-US" {
  return idioma === "en" ? "en-US" : "pt-BR";
}

/** Os textos no idioma da página. Texto faltando ou sobrando em um dos idiomas não compila. */
export function emIdioma<const T, const E>(catalogos: Catalogos<T, E>): MesmaForma<T> {
  return escolherTextos(idiomaDaPagina, catalogos);
}
