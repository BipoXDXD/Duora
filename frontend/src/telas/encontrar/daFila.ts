/** O `state` da navegação de quem sai da tela da fila sem sair da fila. */
export const DA_FILA = { daFila: true } as const;

export function veioDaFila(state: unknown): boolean {
  return typeof state === "object" && state !== null && "daFila" in state && state.daFila === true;
}
