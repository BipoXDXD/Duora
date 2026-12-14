import type { CenarioFront } from "../cenario/tipos";
import { criarContextoDeAudio } from "./contextoDeAudio";
import type { Som, criarSom } from "./som";

type CarregarSom = () => Promise<{ criarSom: typeof criarSom }>;

/**
 * Proxy leve do som para o bundle inicial: cria e retoma o AudioContext sincronamente no gesto
 * (exigência do Safari/WebKit) e carrega Web Audio (`cena/som.ts`) só no primeiro uso real.
 */
export function criarSomSobDemanda(c: CenarioFront, carregarModulo: CarregarSom = () => import("./som")): Som {
  let cenarioAtual = c;
  let ligado = false;
  let contextoLocal: AudioContext | null = null;
  let instancia: Som | null = null;
  let carregando: Promise<Som | null> | null = null;
  let notasPendentes = 0;

  function suspenderSeOcioso(meu: AudioContext | null): void {
    if (!ligado && notasPendentes === 0 && typeof meu?.suspend === "function") {
      void meu.suspend().catch(() => {});
    }
  }

  function desbloquearContextoNoGesto(): Promise<void> | null {
    contextoLocal ??= criarContextoDeAudio();
    if (!contextoLocal) {
      return null;
    }
    return contextoLocal.resume();
  }

  function carregar(): Promise<Som | null> {
    if (instancia !== null) {
      return Promise.resolve(instancia);
    }
    carregando ??= carregarModulo()
      .then((modulo) => {
        const criada = modulo.criarSom(cenarioAtual, contextoLocal);
        instancia = criada;
        if (ligado) {
          criada.definir(true);
        } else {
          suspenderSeOcioso(contextoLocal);
        }
        return criada;
      })
      .catch(() => {
        carregando = null;
        return null;
      });
    return carregando;
  }

  function disparar(acao: (som: Som) => void): void {
    if (instancia !== null) {
      acao(instancia);
      return;
    }
    if (ligado) {
      void carregar().then((som) => {
        if (som !== null && ligado) {
          acao(som);
        }
      });
    }
  }

  return {
    definir(valor) {
      ligado = valor;
      if (!valor) {
        instancia?.definir(false);
        return;
      }
      void desbloquearContextoNoGesto()?.catch(() => {});
      if (instancia !== null) {
        instancia.definir(true);
        return;
      }
      void carregar();
    },
    definirCenario(novo) {
      cenarioAtual = novo;
      instancia?.definirCenario?.(novo);
    },
    evento() {
      disparar((som) => {
        som.evento();
      });
    },
    meteoro() {
      disparar((som) => {
        som.meteoro();
      });
    },
    revelacao() {
      disparar((som) => {
        som.revelacao();
      });
    },
    notas(url, volume) {
      if (instancia !== null) {
        instancia.notas(url, volume);
        return;
      }
      void desbloquearContextoNoGesto()?.catch(() => {});
      notasPendentes += 1;
      void carregar().then((som) => {
        notasPendentes -= 1;
        if (som !== null) {
          som.notas(url, volume);
          return;
        }
        suspenderSeOcioso(contextoLocal);
      });
    },
    desbloquear() {
      if (instancia !== null) {
        instancia.desbloquear();
        return;
      }
      const promessa = desbloquearContextoNoGesto();
      void promessa
        ?.then(() => {
          if (instancia === null) {
            suspenderSeOcioso(contextoLocal);
          }
        })
        .catch(() => {});
    },
  };
}
