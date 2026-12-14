import type { ReactElement } from "react";
import { ERRO_DE_CAMPO, INDISPONIVEL_EM_ALTO_CONTRASTE, seDisponivel } from "../componentes/estilos";
import type { VisaoRevelacaoFoto } from "../dominio/visao";
import { REVELACAO_FOTO } from "./textosDaConversa";

export interface PropsRevelacaoDaFoto {
  revelacaoFoto: VisaoRevelacaoFoto | null | undefined;
  nomeParceiro: string | null | undefined;
  enviando?: boolean;
  erro?: string | null;
  aoConsentir: (aceito: boolean) => void;
}

interface EstadoApresentado {
  texto: string;
  rotuloBotao: string;
  aceitoAoClicar: boolean;
  destaqueSuave: boolean;
  conviteRecebido: boolean;
}

const BOTAO_BASE = [
  "min-h-[44px] max-w-full shrink-0 px-(--e-4) py-(--e-2) rounded-(--raio) text-[0.875rem] font-semibold",
  "cursor-pointer transition-colors duration-[180ms] ease-out motion-reduce:transition-none",
  "focus-visible:[outline:2px_solid_transparent] focus-visible:[outline-offset:2px] focus-visible:[box-shadow:var(--foco)] focus-visible:forced-colors:outline-[Highlight]",
  "aria-disabled:opacity-70 aria-disabled:cursor-progress",
  INDISPONIVEL_EM_ALTO_CONTRASTE,
].join(" ");

const BOTAO_DISCRETO = [
  BOTAO_BASE,
  "border border-ceu-400 [background:none] text-marfim hover:not-aria-disabled:bg-noite-800",
  "forced-colors:border-[ButtonText] forced-colors:text-[ButtonText]",
].join(" ");

const BOTAO_CONVITE = [
  BOTAO_BASE,
  "border border-ambar/70 bg-noite-800 text-ambar hover:not-aria-disabled:bg-noite-700",
  "forced-colors:border-2 forced-colors:border-[Highlight] forced-colors:text-[ButtonText]",
].join(" ");

function descreverEstado(revelacao: VisaoRevelacaoFoto, nomeParceiro: string | null | undefined): EstadoApresentado {
  const nomeLimpo = nomeParceiro?.trim() ?? "";
  const nomeMeio = nomeLimpo !== "" ? nomeLimpo : REVELACAO_FOTO.outraPessoaMeio;
  const nomeInicio = nomeLimpo !== "" ? nomeLimpo : REVELACAO_FOTO.outraPessoaInicio;

  if (!revelacao.voce && !revelacao.parceiro) {
    return {
      texto: REVELACAO_FOTO.explicacao,
      rotuloBotao: REVELACAO_FOTO.suavizar,
      aceitoAoClicar: true,
      destaqueSuave: false,
      conviteRecebido: false,
    };
  }
  if (revelacao.voce && !revelacao.parceiro) {
    return {
      texto: REVELACAO_FOTO.aguardando(nomeMeio),
      rotuloBotao: REVELACAO_FOTO.cancelar,
      aceitoAoClicar: false,
      destaqueSuave: false,
      conviteRecebido: false,
    };
  }
  if (!revelacao.voce && revelacao.parceiro) {
    return {
      texto: REVELACAO_FOTO.parPropos(nomeInicio),
      rotuloBotao: REVELACAO_FOTO.aceitar,
      aceitoAoClicar: true,
      destaqueSuave: false,
      conviteRecebido: true,
    };
  }
  if (!revelacao.marcoAtingido) {
    return {
      texto: REVELACAO_FOTO.aguardandoMarco,
      rotuloBotao: REVELACAO_FOTO.voltarAoDesfoque,
      aceitoAoClicar: false,
      destaqueSuave: false,
      conviteRecebido: false,
    };
  }
  return {
    texto: REVELACAO_FOTO.suavizada,
    rotuloBotao: REVELACAO_FOTO.voltarAoDesfoque,
    aceitoAoClicar: false,
    destaqueSuave: true,
    conviteRecebido: false,
  };
}

/** Controle calmo, mútuo e 100% reversível de revelação gradual da foto durante o encontro. */
export function RevelacaoDaFoto({
  revelacaoFoto,
  nomeParceiro,
  enviando = false,
  erro = null,
  aoConsentir,
}: PropsRevelacaoDaFoto): ReactElement | null {
  if (revelacaoFoto?.disponivel !== true) {
    return null;
  }

  const estado = descreverEstado(revelacaoFoto, nomeParceiro);
  const classeTexto = estado.destaqueSuave
    ? "m-0 flex items-center gap-(--e-2) break-words text-[0.875rem] leading-[1.45] font-semibold text-verde-agua forced-colors:text-[CanvasText]"
    : estado.conviteRecebido
      ? "m-0 break-words text-[0.875rem] leading-[1.45] font-semibold text-marfim"
      : "m-0 break-words text-[0.875rem] leading-[1.45] text-texto-2";

  return (
    <section
      aria-label={REVELACAO_FOTO.regiao}
      className="flex flex-wrap items-center justify-between gap-(--e-3) rounded-(--raio) border border-ceu-600/60 bg-noite-900 px-(--e-3) py-(--e-2) forced-colors:border-[CanvasText]"
    >
      <div className="min-w-0 flex-1 basis-[14rem] grid gap-(--e-1)">
        <p aria-live="polite" className={classeTexto}>
          {estado.destaqueSuave && (
            <svg
              viewBox="0 0 16 16"
              className="size-4 shrink-0 fill-none stroke-current"
              strokeWidth="1.75"
              aria-hidden="true"
            >
              <circle cx="8" cy="8" r="6.25" />
              <path d="M5.25 8.25 7.25 10.25 11 6" strokeLinecap="round" strokeLinejoin="round" />
            </svg>
          )}
          {estado.texto}
        </p>
        <p role="alert" className={ERRO_DE_CAMPO}>
          {erro ?? ""}
        </p>
      </div>
      <button
        type="button"
        className={estado.conviteRecebido ? BOTAO_CONVITE : BOTAO_DISCRETO}
        aria-disabled={enviando ? true : undefined}
        onClick={seDisponivel(enviando, () => {
          aoConsentir(estado.aceitoAoClicar);
        })}
      >
        {estado.rotuloBotao}
      </button>
    </section>
  );
}
