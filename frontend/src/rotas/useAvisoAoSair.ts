import { useEffect } from "react";

/**
 * Com texto por enviar, o navegador pergunta antes de recarregar ou fechar a página. Trocar de idioma no
 * rodapé recarrega, e o texto não fica guardado no aparelho.
 */
export function useAvisoAoSair(haOQuePerder: boolean): void {
  useEffect(() => {
    if (!haOQuePerder) {
      return;
    }
    const perguntar = (evento: BeforeUnloadEvent) => {
      evento.preventDefault();
    };
    window.addEventListener("beforeunload", perguntar);
    return () => {
      window.removeEventListener("beforeunload", perguntar);
    };
  }, [haOQuePerder]);
}
