import type { Visao } from "../dominio/visao";
import type { AcoesDaSessao } from "../sessao/sessao";
import type { Acao } from "../sessao/tipos";
import type { TelaCheia } from "../useTelaCheia";
import { Acoes } from "./Acoes";
import { Falta } from "./Falta";
import { Inventario } from "./Inventario";
import { Resultado } from "./Resultado";

export interface PropsMontagem {
  visao: Visao;
  selecionada: string | null;
  enviando: Acao | null;
  somLigado: boolean;
  acoes: AcoesDaSessao;
  telaCheia: TelaCheia;
  aoAlternarSom: () => void;
}

/**
 * Composição da sala montável (Falta, Inventario, Resultado e Acoes), carregada sob demanda ao
 * entrar na sala. Resultado permanece montado junto para manter #resultado-titulo síncrono na revelação.
 */
export function Montagem({ visao, selecionada, enviando, somLigado, acoes, telaCheia, aoAlternarSom }: PropsMontagem) {
  return (
    // Agrupa as seções sem mudar o layout: no celular elas ainda são reordenadas no painel.
    <div className="montagem contents" id="montagem">
      <Falta visao={visao} />
      <Inventario visao={visao} selecionada={selecionada} enviando={enviando} acoes={acoes} />
      <Resultado
        visao={visao}
        enviando={enviando}
        acoes={acoes}
        telaCheia={telaCheia.telaCheia}
        aoVerPainel={telaCheia.verPainel}
        aoVerCeu={telaCheia.verCeu}
      />
      <Acoes visao={visao} enviando={enviando} somLigado={somLigado} acoes={acoes} aoAlternarSom={aoAlternarSom} />
    </div>
  );
}
