// Textos do movimento da fila: horários com mais gente, espera típica, posição na espera por vaga e
// tempo na fila. Os números chegam prontos da API; aqui só viram frase.

import { deSaoPauloPara, fusoDoNavegador } from "../../fuso";
import { emIdioma, idiomaDaPagina, localeDe } from "../../idioma/idioma";

const LOCALE = localeDe(idiomaDaPagina);
const LISTA = new Intl.ListFormat(LOCALE, { type: "conjunction" });
const HORA = new Intl.DateTimeFormat(LOCALE, { hour: "numeric", timeZone: "UTC" });
const HORA_E_MINUTO = new Intl.DateTimeFormat(LOCALE, { hour: "numeric", minute: "2-digit", timeZone: "UTC" });

const TEXTOS = emIdioma({
  pt: {
    hora: (hora: number, minuto: number) => `${String(hora)}h${minuto === 0 ? "" : String(minuto).padStart(2, "0")}`,
    horasDePico: (horas: string) => `Horários com mais gente: ${horas}.`,
    menosDeUmMinuto: "menos de 1 min",
    cercaDe: (minutos: number) => `cerca de ${String(minutos)} min`,
    esperaTipica: (espera: string) => `Espera típica agora: ${espera}.`,
    vaga: (posicao: number) => `Todos os encontros estão ocupados. Você é a ${String(posicao)}ª pessoa na fila.`,
    tempoEstimado: (espera: string) => `Tempo estimado: ${espera}.`,
    naFilaHaPouco: "Na fila há menos de 1 min.",
    naFilaHa: (minutos: number) => `Na fila há ${String(minutos)} min.`,
  },
  en: {
    hora: (hora: number, minuto: number) =>
      (minuto === 0 ? HORA : HORA_E_MINUTO).format(Date.UTC(2000, 0, 1, hora, minuto)),
    horasDePico: (horas: string) => `Busiest times: ${horas}.`,
    menosDeUmMinuto: "less than 1 min",
    cercaDe: (minutos: number) => `about ${String(minutos)} min`,
    esperaTipica: (espera: string) => `Typical wait right now: ${espera}.`,
    vaga: (posicao: number) => `All hangouts are full right now. You're number ${String(posicao)} in the queue.`,
    tempoEstimado: (espera: string) => `Estimated wait: ${espera}.`,
    naFilaHaPouco: "You've been in the queue for less than 1 min.",
    naFilaHa: (minutos: number) => `You've been in the queue for ${String(minutos)} min.`,
  },
});

const MINUTOS_DO_DIA = 1_440;

function minutos(n: number): string {
  return n < 1 ? TEXTOS.menosDeUmMinuto : TEXTOS.cercaDe(n);
}

/** As horas do dia em ordem, começando pela que vem depois do maior intervalo vazio. */
function aPartirDoMaiorIntervalo(doDia: readonly number[]): number[] {
  let inicio = 0;
  let maior = 0;
  doDia.forEach((hora, i) => {
    const anterior = doDia.at(i - 1) ?? hora;
    const intervalo = i === 0 ? hora + MINUTOS_DO_DIA - anterior : hora - anterior;
    if (intervalo > maior) {
      maior = intervalo;
      inicio = i;
    }
  });
  return [...doDia.slice(inicio), ...doDia.slice(0, inicio)];
}

/**
 * As horas vêm em São Paulo e saem no fuso da pessoa, a partir de onde o movimento começa: o pico que cruza
 * a meia-noite sai "22h, 23h e 0h". null sem dado: a tela não mostra a linha.
 */
export function textoDasHorasDePico(horas: readonly number[], fuso: string = fusoDoNavegador()): string | null {
  if (horas.length === 0) {
    return null;
  }
  const doDia = horas.map((hora) => deSaoPauloPara(fuso, hora)).sort((a, b) => a - b);
  return TEXTOS.horasDePico(
    LISTA.format(aPartirDoMaiorIntervalo(doDia).map((m) => TEXTOS.hora(Math.floor(m / 60), m % 60))),
  );
}

export function textoDaEsperaTipica(minutosDeEspera: number): string {
  return TEXTOS.esperaTipica(minutos(minutosDeEspera));
}

/** A espera por vaga (AGUARDANDO_VAGA); sem estimativa, a última frase some. */
export function textoDaVaga(posicao: number, estimativaMinutos: number | null): string {
  const base = TEXTOS.vaga(posicao);
  return estimativaMinutos === null ? base : `${base} ${TEXTOS.tempoEstimado(minutos(estimativaMinutos))}`;
}

export function textoDoTempoNaFila(segundos: number): string {
  const inteiros = Math.floor(segundos / 60);
  return inteiros < 1 ? TEXTOS.naFilaHaPouco : TEXTOS.naFilaHa(inteiros);
}
