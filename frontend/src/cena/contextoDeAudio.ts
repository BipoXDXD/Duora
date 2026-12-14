/** O Safari antigo só expõe o construtor Web Audio com prefixo webkit. */
type JanelaComAudio = Window & { webkitAudioContext?: typeof AudioContext };

/** Cria um AudioContext no navegador atual; devolve null se Web Audio estiver indisponível. */
export function criarContextoDeAudio(): AudioContext | null {
  const janela: JanelaComAudio = window;
  // O tipo do DOM diz que AudioContext sempre existe; navegadores antigos discordam.
  // eslint-disable-next-line @typescript-eslint/no-unnecessary-condition
  const Contexto = window.AudioContext ?? janela.webkitAudioContext;
  // eslint-disable-next-line @typescript-eslint/no-unnecessary-condition
  return Contexto ? new Contexto() : null;
}
