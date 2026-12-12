import { useState } from "react";
import { idiomaDaPagina } from "../idioma/idioma";
import { trocarIdioma } from "../idioma/trocar";
import { LINK_DO_RODAPE, seDisponivel } from "./estilos";
import { RODAPE } from "./textos";

// eslint-disable-next-line no-restricted-syntax -- cada idioma aparece no próprio idioma, nas duas versões da página
const IDIOMAS = [["en", "English"], ["pt", "Português"]] as const; // prettier-ignore

interface PropsDoSeletor {
  /** Roda no toque, antes da troca, que recarrega a página: a hora de guardar o que se perderia. */
  antesDeTrocar?: () => void;
  className?: string;
}

/** Os dois idiomas do site: o atual é texto, o outro é o botão que troca. */
export function SeletorDeIdioma({ antesDeTrocar, className = "" }: PropsDoSeletor) {
  const [trocando, setTrocando] = useState(false);
  return (
    <nav aria-label={RODAPE.idioma} className={`flex gap-x-(--e-4) text-[0.875rem] leading-[1.4] ${className}`}>
      {IDIOMAS.map(([idioma, nome]) =>
        idioma === idiomaDaPagina ? (
          <span
            key={idioma}
            lang={idioma}
            aria-current="true"
            className="inline-flex items-center min-h-[44px] text-marfim"
          >
            {nome}
          </span>
        ) : (
          <button
            key={idioma}
            type="button"
            lang={idioma}
            className={`p-0 border-0 [background:none] [font:inherit] cursor-pointer aria-disabled:opacity-70 aria-disabled:cursor-progress ${LINK_DO_RODAPE}`}
            aria-disabled={trocando ? true : undefined}
            onClick={seDisponivel(trocando, () => {
              setTrocando(true);
              antesDeTrocar?.();
              // Só volta aqui se a página não recarregou: a troca falhou, ou a pessoa preferiu ficar.
              const liberar = () => {
                setTrocando(false);
              };
              trocarIdioma(idioma).then(liberar, liberar);
            })}
          >
            {nome}
          </button>
        ),
      )}
    </nav>
  );
}
