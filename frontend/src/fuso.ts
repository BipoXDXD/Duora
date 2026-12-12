// O fuso da pessoa, pelo navegador. Sem DOM: o service worker também usa.

const MINUTOS_DO_DIA = 24 * 60;

export function fusoDoNavegador(): string {
  return new Intl.DateTimeFormat().resolvedOptions().timeZone;
}

/** O minuto do dia que o relógio do fuso marca no instante. */
function minutoDoDia(fuso: string, instante: Date): number {
  const relogio = new Intl.DateTimeFormat("en-GB", {
    timeZone: fuso,
    hour: "2-digit",
    minute: "2-digit",
    hourCycle: "h23",
  }).format(instante);
  const [horas = 0, minutos = 0] = relogio.split(":").map(Number);
  return horas * 60 + minutos;
}

/**
 * Uma hora cheia de São Paulo, como a API conta o movimento, no relógio do outro fuso: o minuto do dia, que
 * pode ser de véspera ou do dia seguinte. A diferença entre os fusos é a de `agora` (horário de verão).
 */
export function deSaoPauloPara(fuso: string, hora: number, agora: Date = new Date()): number {
  try {
    const diferenca = minutoDoDia(fuso, agora) - minutoDoDia("America/Sao_Paulo", agora);
    return (hora * 60 + diferenca + MINUTOS_DO_DIA) % MINUTOS_DO_DIA;
  } catch {
    // RangeError: o navegador não conhece o fuso.
    return hora * 60;
  }
}
