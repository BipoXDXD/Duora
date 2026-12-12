// A troca do idioma do site: grava a escolha neste aparelho e recarrega a página, porque os textos são
// resolvidos na carga (idioma.ts).

import { gravarIdiomaDaConta, obterConta } from "../api/estadoDaConta";
import { idiomaDaPagina, idiomaEscolhido, NOME_DO_COOKIE, type Idioma } from "./idioma";

const UM_ANO_EM_SEGUNDOS = 31_536_000;
const ESPERA_DO_SERVIDOR_MS = 3_000;

/**
 * O endereço em que o documento abriu. Os links de convite e de e-mail trazem o token no fragmento, que a
 * carga tira da barra: sem devolvê-lo, a recarga perderia o convite ou o link de entrada.
 */
const naCarga = { caminho: location.pathname, fragmento: location.hash };

/** O convite que não vale mais não volta na recarga. */
export function esquecerFragmento(): void {
  naCarga.fragmento = "";
}

function recarregar(): void {
  if (location.pathname === naCarga.caminho && location.hash === "" && naCarga.fragmento !== "") {
    history.replaceState(history.state, "", location.pathname + location.search + naCarga.fragmento);
  }
  location.reload();
}

/** Grava a escolha e diz se o navegador a guardou. */
function gravarEscolha(idioma: Idioma): boolean {
  const seguro = location.protocol === "https:" ? "; Secure" : "";
  document.cookie = `${NOME_DO_COOKIE}=${idioma}; Path=/; Max-Age=${String(UM_ANO_EM_SEGUNDOS)}; SameSite=Lax${seguro}`;
  return idiomaEscolhido(document.cookie) === idioma;
}

/** Com sessão, os e-mails e avisos passam ao idioma novo. Se falhar, a conta acompanha na próxima troca. */
async function avisarServidor(idioma: Idioma): Promise<void> {
  try {
    if ((await obterConta()) !== null) {
      await gravarIdiomaDaConta(idioma);
    }
  } catch {
    // A escolha já vale neste aparelho.
  }
}

/** A escolha da pessoa no seletor. Recarrega a página mesmo que o servidor falhe ou demore. */
export async function trocarIdioma(idioma: Idioma): Promise<void> {
  gravarEscolha(idioma);
  await Promise.race([avisarServidor(idioma), new Promise((resolver) => setTimeout(resolver, ESPERA_DO_SERVIDOR_MS))]);
  recarregar();
}

let acompanhou = false;

/**
 * O aparelho sem escolha adota o idioma da conta. Decide uma vez por carga: o idioma que muda depois, em
 * outro aparelho, não recarrega a página no meio do uso. Com os cookies bloqueados não recarrega, porque
 * a página voltaria igual e recarregaria para sempre.
 */
export function acompanharConta(idioma: Idioma): void {
  if (acompanhou) {
    return;
  }
  acompanhou = true;
  if (idiomaEscolhido(document.cookie) === null && idioma !== idiomaDaPagina && gravarEscolha(idioma)) {
    recarregar();
  }
}
