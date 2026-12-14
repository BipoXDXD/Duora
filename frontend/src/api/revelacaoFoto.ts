import type { Visao } from "../dominio/visao";
import { requisitarHttp } from "./http";

/** Registra ou revoga o consentimento de revelação gradual da foto no encontro ativo. */
export async function consentirRevelacaoFoto(aceito: boolean): Promise<Visao> {
  const resposta = await requisitarHttp("POST", "/encontro/revelacao-foto/consentimento", {
    corpo: { aceito },
  });
  return resposta.dados as Visao;
}
