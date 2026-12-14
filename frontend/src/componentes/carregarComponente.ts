import { type ComponentType, type ReactNode, createElement, useEffect, useState } from "react";

export interface OpcoesDeCarga {
  aoFalhar?: (tentarDeNovo: () => void) => ReactNode;
}

/** Cria componente carregado sob demanda no primeiro mount, sem usar React.Suspense nem timers internos. */
export function carregarComponente<P extends object>(
  importar: () => Promise<ComponentType<P>>,
  opcoes?: OpcoesDeCarga,
): ComponentType<P> {
  let atual: ComponentType<P> | null = null;
  let emVoo: Promise<ComponentType<P> | null> | null = null;

  function carregar(): Promise<ComponentType<P> | null> {
    if (atual !== null) return Promise.resolve(atual);
    if (emVoo === null) {
      emVoo = importar()
        .then((carregado) => {
          atual = carregado;
          return carregado;
        })
        .catch(() => {
          emVoo = null;
          return null;
        });
    }
    return emVoo;
  }

  return function ComponenteSobDemanda(props: P) {
    const [componente, setComponente] = useState<ComponentType<P> | null>(() => atual);
    const [falhou, setFalhou] = useState(false);

    useEffect(() => {
      if (atual !== null || falhou) return;
      let cancelado = false;
      void carregar().then((carregado) => {
        if (cancelado) return;
        if (carregado !== null) {
          setComponente(() => carregado);
        } else {
          setFalhou(true);
        }
      });
      return () => {
        cancelado = true;
      };
    }, [falhou]);

    const ativo = atual ?? componente;
    if (ativo !== null) {
      return createElement(ativo, props);
    }
    if (falhou && opcoes?.aoFalhar) {
      return opcoes.aoFalhar(() => {
        setFalhou(false);
      });
    }
    return null;
  };
}
