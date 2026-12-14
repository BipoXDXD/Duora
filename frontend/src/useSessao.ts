// A ponte entre a Sessao (sem React) e a tela: lê o retrato com useSyncExternalStore e, depois de
// cada commit, faz com o foco o que o desenhar() do main.js antigo fazia, na mesma ordem.

import { type RefObject, useCallback, useEffect, useLayoutEffect, useRef, useSyncExternalStore } from "react";
import type { MarcasDaCena } from "./cena/overlay";
import type { CenaRef } from "./componentes/Cena";
import type { Fase, Visao } from "./dominio/visao";
import { destinoDoFoco, levarFocoSeSumiu, observarFoco } from "./sessao/foco";
import { naoAlcancavel } from "./sessao/naoAlcancavel";
import type { EstadoDaSessao, PedidoDeFoco, Sessao } from "./sessao/sessao";
import type { Tela } from "./sessao/tipos";

/** A visão da sala, nas telas que têm uma. */
export function visaoDaTela(estado: EstadoDaSessao): Visao | null {
  return estado.tela === "convite" || estado.tela === "montagem" ? estado.visao : null;
}

/** A visão que a cena desenha: nenhuma quando a sessão terminou, mesmo com a tela parada. */
export function visaoDaCena(estado: EstadoDaSessao): Visao | null {
  return estado.cenaVazia ? null : visaoDaTela(estado);
}

const SEM_MARCAS: MarcasDaCena = { selecionada: null, sugerindo: null, destaques: [] };

/** O que a sessão marca na cena: só a montagem tem seleção, sugestão e destaques. */
export function marcasDaCena(estado: EstadoDaSessao): MarcasDaCena {
  if (estado.tela !== "montagem") {
    return SEM_MARCAS;
  }
  const { selecionada, sugerindo, destaques } = estado;
  return { selecionada, sugerindo, destaques };
}

function focarPorSeletor(seletor: string): boolean {
  const alvo = document.querySelector<HTMLElement>(seletor);
  alvo?.focus();
  return alvo !== null;
}

/** A peça no inventário, não o botão dela na cena (os dois têm data-peca). */
function seletorItem(peca: string): string {
  const segura = typeof CSS !== "undefined" && typeof CSS.escape === "function" ? CSS.escape(peca) : peca;
  return `#inventario [data-peca="${segura}"]`;
}

function focarItem(peca: string): boolean {
  return focarPorSeletor(seletorItem(peca));
}

/** Cada alvo do PedidoDeFoco no elemento da página que o main.js antigo focava. Devolve o seletor pendente se ainda não existir. */
function aplicarFoco(pedido: PedidoDeFoco, cena: CenaRef | null): string | null {
  switch (pedido.alvo) {
    case "apelido":
      focarPorSeletor("#apelido");
      return null;
    case "link-convite":
      return focarPorSeletor("#link-convite") ? null : "#link-convite";
    case "titulo-encontro":
      return focarPorSeletor("#encontro-titulo") ? null : "#encontro-titulo";
    case "titulo-encerrado":
      return focarPorSeletor("#encerrado-titulo") ? null : "#encerrado-titulo";
    case "sair":
      focarPorSeletor("#sair");
      return null;
    case "continuar":
      focarPorSeletor("#continuar");
      return null;
    case "primeiro-lugar":
      cena?.focarPrimeiroLugar();
      return null;
    case "item":
      return focarItem(pedido.peca) ? null : seletorItem(pedido.peca);
    case "apos-recusa":
      if (!cena?.focarPrimeiroLugar()) {
        return focarItem(pedido.peca) ? null : seletorItem(pedido.peca);
      }
      return null;
    case "peca-na-cena":
      cena?.focarPeca(pedido.peca);
      return null;
    default:
      naoAlcancavel(pedido);
  }
}

/**
 * O retrato da sessão para a tela. Depois de cada mudança dela, já com o DOM novo:
 *  1. se o elemento focado antes do render sumiu (ou o foco estava no body e a fase mudou), o foco
 *     vai ao destino da fase (a Cena, que é filha, já devolveu o foco dos botões que ela redesenha);
 *  2. o foco pedido pela sessão, se houver, vence.
 */
export function useSessao(sessao: Sessao, refCena: RefObject<CenaRef | null>): EstadoDaSessao {
  // O elemento focado antes do render que a mudança vai causar; undefined: nada mudou na sessão.
  const ativoAntes = useRef<Element | null | undefined>(undefined);
  // A fase/tela do último desenho com sala: trocar de tela com o foco no body também leva o foco ao destino.
  const faseDesenhada = useRef<Fase | null>(null);
  const telaDesenhada = useRef<Tela | null>(null);
  const cancelarFocoPendente = useRef<(() => void) | null>(null);

  useEffect(() => () => cancelarFocoPendente.current?.(), []);

  const assinar = useCallback(
    (avisarReact: () => void) =>
      sessao.assinar(() => {
        if (ativoAntes.current === undefined) {
          ativoAntes.current = document.activeElement;
        }
        avisarReact();
      }),
    [sessao],
  );
  const estado = useSyncExternalStore(assinar, sessao.obter);

  useLayoutEffect(() => {
    const ativo = ativoAntes.current;
    if (ativo === undefined) {
      return;
    }
    ativoAntes.current = undefined;
    const limparFocoPendente = () => {
      cancelarFocoPendente.current?.();
      cancelarFocoPendente.current = null;
    };
    const observarComGuarda = (seletor: string, focar?: (alvo: HTMLElement) => void) => {
      limparFocoPendente();
      const emEspera = document.activeElement;
      const focoIntacto = () => document.activeElement === emEspera || document.activeElement === document.body;
      cancelarFocoPendente.current = observarFoco(seletor, focoIntacto, focar);
    };
    const visao = visaoDaTela(estado);
    const proximaFase = visao?.fase ?? null;
    if (telaDesenhada.current !== estado.tela || faseDesenhada.current !== proximaFase) {
      limparFocoPendente();
    }
    let moveuParaFase = false;
    if (visao === null) {
      faseDesenhada.current = null;
    } else {
      // A primeira tela da sessão (fase nula) também conta como troca: no Safari o clique não foca
      // o botão, então o foco cai no body quando a tela de entrada some.
      moveuParaFase = levarFocoSeSumiu(ativo, faseDesenhada.current !== visao.fase, visao.fase, document);
      faseDesenhada.current = visao.fase;
    }
    telaDesenhada.current = estado.tela;
    const pedido = sessao.consumirFoco();
    if (pedido !== null) {
      limparFocoPendente();
      const seletorPendente = aplicarFoco(pedido, refCena.current);
      if (seletorPendente !== null) {
        observarComGuarda(seletorPendente);
      }
      return;
    }
    if (moveuParaFase && visao !== null) {
      if (visao.fase === "MONTANDO" && document.querySelector("#montagem") === null) {
        observarComGuarda("#montagem", () => {
          destinoDoFoco("MONTANDO", document)?.focus();
        });
        return;
      }
      const seletor =
        visao.fase === "REVELADO" ? "#resultado-titulo" : visao.fase === "AGUARDANDO_PAR" ? "#link-convite" : null;
      if (seletor !== null && document.querySelector(seletor) === null) {
        observarComGuarda(seletor);
      }
    }
  }, [estado, sessao, refCena]);

  return estado;
}
