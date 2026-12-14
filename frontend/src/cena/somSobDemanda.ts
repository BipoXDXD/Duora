import type { CenarioFront } from "../cenario/tipos";
import type { Som, criarSom } from "./som";

type JanelaComAudio = Window & { webkitAudioContext?: typeof AudioContext };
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

  function desbloquearContextoNoGesto(): AudioContext | null {
    if (!contextoLocal) {
      const janela: JanelaComAudio = window;
      // eslint-disable-next-line @typescript-eslint/no-unnecessary-condition
      const Contexto = window.AudioContext ?? janela.webkitAudioContext;
      // eslint-disable-next-line @typescript-eslint/no-unnecessary-condition
      if (!Contexto) {
        return null;
      }
      contextoLocal = new Contexto();
    }
    contextoLocal.resume().catch(() => {});
    return contextoLocal;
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
        }
        return criada;
      })
      .catch(() => {
        carregando = null;
        return null;
      });
    return carregando;
  }

  return {
    definir(valor) {
      ligado = valor;
      if (!valor) {
        instancia?.definir(false);
        return;
      }
      desbloquearContextoNoGesto();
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
      if (instancia !== null) {
        instancia.evento();
        return;
      }
      if (ligado) {
        void carregar().then((som) => som?.evento());
      }
    },
    meteoro() {
      if (instancia !== null) {
        instancia.meteoro();
        return;
      }
      if (ligado) {
        void carregar().then((som) => som?.meteoro());
      }
    },
    revelacao() {
      if (instancia !== null) {
        instancia.revelacao();
        return;
      }
      if (ligado) {
        void carregar().then((som) => som?.revelacao());
      }
    },
    notas(url, volume) {
      desbloquearContextoNoGesto();
      void carregar().then((som) => {
        som?.notas(url, volume);
      });
    },
    desbloquear() {
      desbloquearContextoNoGesto();
      instancia?.desbloquear();
    },
  };
}
