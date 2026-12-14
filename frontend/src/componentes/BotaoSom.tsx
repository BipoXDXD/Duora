import { BOTAO_TEXTO } from "./estilos";
import { ACOES } from "./textos";

export interface PropsBotaoSom {
  somLigado: boolean;
  aoAlternarSom: () => void;
  /** Fora da montagem o botão continua na página, oculto, como no HTML antigo: o estado do som não some com a tela. */
  oculto?: boolean;
}

/** Estado do som: aria-pressed para leitores de tela; o texto visível fica fora do nome. */
export function BotaoSom({ somLigado, aoAlternarSom, oculto = false }: PropsBotaoSom) {
  return (
    <button
      type="button"
      className={`botao-som ${BOTAO_TEXTO}`}
      id="som"
      aria-pressed={somLigado}
      hidden={oculto}
      onClick={aoAlternarSom}
    >
      {ACOES.som}{" "}
      <span className="estado-som" id="estado-som" aria-hidden="true">
        {somLigado ? ACOES.ligado : ACOES.desligado}
      </span>
    </button>
  );
}
