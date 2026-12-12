// Substituto temporário: a versão de verdade vem da frente "abertura", com a mesma assinatura.

import type { Idioma } from "./idioma";

export function trocarIdioma(_idioma: Idioma): Promise<void> {
  return Promise.resolve();
}

export function acompanharConta(_idioma: Idioma): void {
  // Sem efeito até a troca.
}
