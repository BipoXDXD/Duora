// Textos do encontro exibidos no painel; carregados sob demanda com os componentes do encontro.
export const encontro = {
  ENCONTRO: {
    fotoDe: (nome: string) => `Foto de ${nome}`,
    fotoSuaveDe: (nome: string) => `Foto suavemente revelada de ${nome}`,
    restante: (minutos: string) => `Faltam ${minutos} min`,
    faltam5: "Faltam 5 minutos.",
    tentarDeNovo: "Tentar de novo",
    entrarDeNovo: "Entrar de novo",
    encontrarPessoas: "Encontrar pessoas",
    pediuParaEncerrar: (parceiro: string) => `Você pediu para encerrar agora. Esperando ${parceiro} responder.`,
    querEncerrar: (parceiro: string) => `${parceiro} quer encerrar o encontro agora.`,
    encerrar: "Encerrar",
    continuar: "Continuar",
    sair: "Sair",
    confirmarSaida: "Sair agora? Você vai direto para a sua decisão.",
    sairAgora: "Sair agora",
    saindo: "Enviando…",
  },
};

export type TextosDoEncontro = typeof encontro;
