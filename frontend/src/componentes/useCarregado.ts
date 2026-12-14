import { type ComponentType, createElement, useEffect, useState } from "react";

/** Cria componente carregado sob demanda no primeiro mount, sem usar React.Suspense nem timers internos. */
export function carregarComponente<P extends object>(importar: () => Promise<ComponentType<P>>): ComponentType<P> {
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

    useEffect(() => {
      if (atual !== null) return;
      let cancelado = false;
      void carregar().then((carregado) => {
        if (!cancelado && carregado !== null) {
          setComponente(() => carregado);
        }
      });
      return () => {
        cancelado = true;
      };
    }, []);

    const ativo = atual ?? componente;
    return ativo ? createElement(ativo, props) : null;
  };
}
