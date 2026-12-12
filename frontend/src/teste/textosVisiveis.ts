// O que a pessoa lê ou ouve numa tela: o texto, os nomes e as dicas dos elementos e o título da aba.

const ATRIBUTOS = ["aria-label", "aria-description", "alt", "title", "placeholder"];

/** O nome do idioma no seletor, que se diz em português mesmo na página em inglês. */
const EM_PORTUGUES = 'body [lang="pt"]';

/** Um item por texto, inclusive o de blocos escondidos (`hidden`), que aparecem em outro estado. */
export function textosVisiveis(): string[] {
  const nos = document.createTreeWalker(document.body, NodeFilter.SHOW_TEXT);
  const textos = [document.title];
  while (nos.nextNode()) {
    if (!nos.currentNode.parentElement?.closest(EM_PORTUGUES)) {
      textos.push(nos.currentNode.textContent ?? "");
    }
  }
  for (const elemento of document.body.querySelectorAll("*")) {
    textos.push(...ATRIBUTOS.map((atributo) => elemento.getAttribute(atributo) ?? ""));
  }
  return textos.map((texto) => texto.trim()).filter((texto) => texto !== "");
}
