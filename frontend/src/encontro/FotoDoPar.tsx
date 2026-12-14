import type { Parceiro } from "../dominio/visao";
import { FotoOuSilhueta } from "../componentes/FotoOuSilhueta";
import { ENCONTRO } from "./textos";

const FOTO_BORRADA = /^\/api\/fotos\/[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}\/borrada$/;
const FOTO_SUAVE = /^\/api\/fotos\/[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}\/suave$/;

function urlSegura(recebida: unknown, padrao: RegExp): string | null {
  return typeof recebida === "string" && recebida === recebida.trim() && padrao.test(recebida) ? recebida : null;
}

/** Só as variantes eleitas pelo servidor (/suave quando ativa, com fallback seguro para /borrada). */
export function FotoDoPar({ parceiro }: { parceiro: Parceiro }) {
  const suave = urlSegura(parceiro.fotoSuaveUrl, FOTO_SUAVE);
  const borrada = urlSegura(parceiro.fotoBorradaUrl, FOTO_BORRADA);
  const url = suave ?? borrada;
  const alt = suave !== null ? ENCONTRO.fotoSuaveDe(parceiro.nome) : ENCONTRO.fotoDe(parceiro.nome);
  return <FotoOuSilhueta url={url} alt={alt} tamanho="pequeno" carregamento="eager" />;
}
