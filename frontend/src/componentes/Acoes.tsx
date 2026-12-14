import { useCenario } from "../cenario/contexto";
import { textoMotivoConfirmacao } from "../dominio/mensagens";
import { aberturaAtiva, type Visao } from "../dominio/visao";
import type { AcoesDaSessao } from "../sessao/sessao";
import type { Acao } from "../sessao/tipos";
import { BOTAO_PRIMARIO, seDisponivel } from "./estilos";
import { BotaoSom } from "./BotaoSom";
import { ACOES, COMUNS } from "./textos";

export { BotaoSom } from "./BotaoSom";

interface PropsAcoes {
  visao: Visao;
  enviando: Acao | null;
  somLigado: boolean;
  /** confirmar: confirma a composição ou, se você já confirmou, volta a ajustar; quem decide é a sessão. */
  acoes: Pick<AcoesDaSessao, "confirmar">;
  aoAlternarSom: () => void;
}

/**
 * Confirmação e som. Na noite revelada some só a confirmação; o som continua acessível para os
 * meteoros. Durante a abertura o bloco inteiro some: a lanterna na cena é a única ação.
 */
export function Acoes({ visao, enviando, somLigado, acoes, aoAlternarSom }: PropsAcoes) {
  const c = useCenario();
  const voceConfirmou = visao.prontos.voce;
  const revelado = visao.fase === "REVELADO";
  const indisponivel = enviando !== null || (!visao.confirmacao.podeConfirmar && !voceConfirmou);
  let textoPronto = voceConfirmou ? ACOES.voltarAAjustar : c.textos.pronto;
  if (enviando === "pronto") {
    textoPronto = COMUNS.enviando;
  }

  return (
    <div
      className="acoes grid gap-(--e-2) mt-auto celular:order-5 celular-deitado:order-5"
      hidden={aberturaAtiva(visao)}
    >
      <button
        type="button"
        className={BOTAO_PRIMARIO}
        id="pronto"
        aria-disabled={indisponivel ? true : undefined}
        hidden={revelado}
        onClick={seDisponivel(indisponivel, () => void acoes.confirmar())}
      >
        {textoPronto}
      </button>
      <p className="motivo m-0 text-texto-2 text-[0.875rem] min-h-[1.3em]" id="motivo" hidden={revelado}>
        {textoMotivoConfirmacao(visao, c)}
      </p>
      <BotaoSom somLigado={somLigado} aoAlternarSom={aoAlternarSom} />
    </div>
  );
}
