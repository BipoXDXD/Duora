import { afterEach, describe, expect, it, vi } from "vitest";
import { consentirRevelacaoFoto } from "./revelacaoFoto";

function responder(status: number, corpo?: unknown) {
  const fetchFalso = vi.fn<typeof fetch>(() => {
    const json = corpo === undefined ? null : JSON.stringify(corpo);
    const tipo: Record<string, string> = json === null ? {} : { "Content-Type": "application/json" };
    return Promise.resolve(new Response(json, { status, headers: tipo }));
  });
  vi.stubGlobal("fetch", fetchFalso);
  return fetchFalso;
}

function chamada(fetchFalso: ReturnType<typeof responder>) {
  const [url, init] = fetchFalso.mock.calls[0] ?? [];
  return { url, metodo: init?.method, corpo: init?.body, cabecalhos: new Headers(init?.headers) };
}

afterEach(() => {
  vi.unstubAllGlobals();
});

describe("consentirRevelacaoFoto", () => {
  it("enviaPOSTParaConsentimentoComAceitoTrueERetornaVisao", async () => {
    const visaoEsperada = {
      fase: "MONTANDO",
      versao: 2,
      revelacaoFoto: {
        disponivel: true,
        voce: true,
        parceiro: false,
        ativa: false,
        marcoAtingido: false,
      },
    };
    const fetchFalso = responder(200, visaoEsperada);

    const visao = await consentirRevelacaoFoto(true);

    const { url, metodo, corpo, cabecalhos } = chamada(fetchFalso);
    expect(url).toBe("/api/encontro/revelacao-foto/consentimento");
    expect(metodo).toBe("POST");
    expect(JSON.parse(corpo as string)).toEqual({ aceito: true });
    expect(cabecalhos.get("X-Duora")).toBe("1");
    expect(visao).toEqual(visaoEsperada);
  });

  it("enviaPOSTComAceitoFalseParaRevogarConsentimento", async () => {
    const visaoEsperada = {
      fase: "MONTANDO",
      versao: 3,
      revelacaoFoto: {
        disponivel: true,
        voce: false,
        parceiro: true,
        ativa: false,
        marcoAtingido: true,
      },
    };
    const fetchFalso = responder(200, visaoEsperada);

    const visao = await consentirRevelacaoFoto(false);

    const { url, metodo, corpo } = chamada(fetchFalso);
    expect(url).toBe("/api/encontro/revelacao-foto/consentimento");
    expect(metodo).toBe("POST");
    expect(JSON.parse(corpo as string)).toEqual({ aceito: false });
    expect(visao).toEqual(visaoEsperada);
  });

  it("propagaErroDoServidorQuandoExperimentoDesligado", async () => {
    responder(409, { codigo: "ACAO_DE_ENCONTRO_INVALIDA", mensagem: "Ação inválida." });

    await expect(consentirRevelacaoFoto(true)).rejects.toMatchObject({
      status: 409,
      codigo: "ACAO_DE_ENCONTRO_INVALIDA",
    });
  });
});
