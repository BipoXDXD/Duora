import type { ReactElement } from "react";
import type { AvaliacaoDoPiloto, ResultadoDoCriterio } from "./api";

const ROTULO_RESULTADO: Record<ResultadoDoCriterio, string> = {
  AMOSTRA_INSUFICIENTE: "Amostra insuficiente",
  VALIDADO: "Validado",
  PARCIAL: "Parcial",
  NAO_VALIDADO: "Não validado",
};

function classesSelo(resultado: ResultadoDoCriterio): string {
  switch (resultado) {
    case "VALIDADO":
      return "border-verde-agua/60 bg-noite-950 text-verde-agua forced-colors:border-2 forced-colors:border-[Highlight] forced-colors:bg-[Highlight] forced-colors:text-[HighlightText]";
    case "PARCIAL":
      return "border-ambar/60 border-dashed bg-noite-950 text-ambar forced-colors:border-2 forced-colors:border-dashed forced-colors:border-[CanvasText]";
    case "NAO_VALIDADO":
      return "border-coral bg-noite-950 text-coral forced-colors:border-2 forced-colors:border-double forced-colors:border-[CanvasText]";
    case "AMOSTRA_INSUFICIENTE":
      return "border-ceu-600 border-dotted bg-noite-950 text-texto-2 forced-colors:border forced-colors:border-dotted forced-colors:border-[CanvasText]";
  }
}

function IconeDeStatus({ resultado }: { resultado: ResultadoDoCriterio }): ReactElement {
  switch (resultado) {
    case "VALIDADO":
      return (
        <svg
          viewBox="0 0 12 12"
          className="size-3 shrink-0 fill-none stroke-current"
          strokeWidth="2"
          strokeLinecap="round"
          strokeLinejoin="round"
          aria-hidden="true"
        >
          <polyline points="2 6.5 5 9 10 3" />
        </svg>
      );
    case "PARCIAL":
      return (
        <svg
          viewBox="0 0 12 12"
          className="size-3 shrink-0 fill-none stroke-current"
          strokeWidth="2"
          strokeLinecap="round"
          aria-hidden="true"
        >
          <line x1="2.5" y1="6" x2="9.5" y2="6" />
        </svg>
      );
    case "NAO_VALIDADO":
      return (
        <svg
          viewBox="0 0 12 12"
          className="size-3 shrink-0 fill-none stroke-current"
          strokeWidth="2"
          strokeLinecap="round"
          aria-hidden="true"
        >
          <line x1="3" y1="3" x2="9" y2="9" />
          <line x1="9" y1="3" x2="3" y2="9" />
        </svg>
      );
    case "AMOSTRA_INSUFICIENTE":
      return (
        <svg viewBox="0 0 12 12" className="size-3 shrink-0 fill-current" aria-hidden="true">
          <circle cx="3" cy="6" r="1" />
          <circle cx="6" cy="6" r="1" />
          <circle cx="9" cy="6" r="1" />
        </svg>
      );
  }
}

function textoFaltante(quantidade: number, singular: string, plural: string): string {
  return quantidade === 1
    ? `Falta 1 ${singular} para avaliar.`
    : `Faltam ${String(quantidade)} ${plural} para avaliar.`;
}

/**
 * Exibe a avaliação do critério de sucesso do piloto, sugestão de próximo passo,
 * alertas de guarda-corpos (denúncias e SLA) e amostra mínima restante.
 */
export function CartaoDoCriterio({ avaliacao }: { avaliacao: AvaliacaoDoPiloto }): ReactElement {
  return (
    <section
      aria-labelledby="titulo-criterio-piloto"
      className="p-(--e-5) rounded-(--raio) border border-ceu-600 bg-noite-800 grid gap-(--e-4) min-w-0 forced-colors:border-[CanvasText]"
    >
      <div className="flex flex-wrap items-center justify-between gap-(--e-3)">
        <div className="grid gap-(--e-1)">
          <h2 id="titulo-criterio-piloto" className="m-0 font-titulo font-semibold text-[1.25rem] text-marfim">
            Critério de sucesso
          </h2>
          <p className="m-0 text-[0.875rem] text-texto-3 tabular-nums">
            Semanas decorridas: {String(avaliacao.semanasDecorridas)}
          </p>
        </div>
        <span
          className={`inline-flex items-center gap-1.5 px-3 py-1 rounded-md border text-[0.8125rem] font-semibold ${classesSelo(avaliacao.resultado)}`}
        >
          <IconeDeStatus resultado={avaliacao.resultado} />
          {ROTULO_RESULTADO[avaliacao.resultado]}
        </span>
      </div>

      <p className="m-0 text-marfim text-[1rem] font-semibold">{avaliacao.sugestao}</p>

      {(avaliacao.encontrosFaltantes > 0 || avaliacao.respostasFaltantes > 0) && (
        <ul role="list" className="m-0 p-0 list-none grid gap-(--e-1) text-[0.875rem] text-texto-2 tabular-nums">
          {avaliacao.encontrosFaltantes > 0 && (
            <li>{textoFaltante(avaliacao.encontrosFaltantes, "encontro concluído", "encontros concluídos")}</li>
          )}
          {avaliacao.respostasFaltantes > 0 && (
            <li>{textoFaltante(avaliacao.respostasFaltantes, "resposta de feedback", "respostas de feedback")}</li>
          )}
        </ul>
      )}

      {avaliacao.alertas.length > 0 && (
        <div className="p-(--e-3) rounded-(--raio) border border-coral bg-noite-950 grid gap-(--e-1) forced-colors:border-2 forced-colors:border-[CanvasText]">
          <p className="m-0 text-[0.8125rem] font-semibold uppercase tracking-wide text-coral">
            Alertas de guarda-corpo
          </p>
          <ul role="list" className="m-0 pl-(--e-4) grid gap-(--e-1) text-[0.9375rem] text-coral">
            {avaliacao.alertas.map((alerta) => (
              <li key={alerta}>{alerta}</li>
            ))}
          </ul>
        </div>
      )}
    </section>
  );
}
