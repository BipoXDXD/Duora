import { act, render, screen } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { afterEach, describe, expect, it, vi } from "vitest";
import type { TipoDeDocumento } from "../../api/verificacao";
import type { AvisoDoDocumento, LadoDoDocumento } from "./etapas";
import { EnvioDeDocumento } from "./EnvioDeDocumento";
import { VERIFICACAO_DE_IDADE } from "./textos";

/** O jsdom não decodifica imagem: a redução devolve um blob conhecido e a prévia não desenha nada. */
const fotos = vi.hoisted(() => ({
  reduzirFoto: vi.fn<(arquivo: File) => Promise<Blob>>(),
  desenharPrevia: vi.fn<(canvas: HTMLCanvasElement, foto: Blob, desistencia: AbortSignal) => Promise<void>>(() =>
    Promise.resolve(),
  ),
}));
vi.mock("./fotos", () => fotos);

const TEXTOS = VERIFICACAO_DE_IDADE.documento;
const FRENTE = new Blob(["frente"], { type: "image/jpeg" });
const VERSO = new Blob(["verso"], { type: "image/jpeg" });
const ARQUIVO = new File(["bytes"], "IMG_0001.jpg", { type: "image/jpeg" });

interface Opcoes {
  tipo?: TipoDeDocumento;
  frente?: Blob;
  verso?: Blob;
  aviso?: AvisoDoDocumento;
  envios?: number;
}

function abrir({ tipo = "PASSAPORTE", frente, verso, aviso, envios = 2 }: Opcoes = {}) {
  const aoTrocarTipo = vi.fn<(tipo: TipoDeDocumento) => void>();
  const aoEscolher = vi.fn<(lado: LadoDoDocumento, foto: Blob | null) => void>();
  const aoFazerSelfie = vi.fn<() => void>();
  const tela = (opcoes: Opcoes) => (
    <EnvioDeDocumento
      tipo={opcoes.tipo ?? tipo}
      {...(opcoes.frente === undefined ? {} : { frente: opcoes.frente })}
      {...(opcoes.verso === undefined ? {} : { verso: opcoes.verso })}
      {...(opcoes.aviso === undefined ? {} : { aviso: opcoes.aviso })}
      envios={envios}
      emailDoEncarregado="encarregado@duora.test"
      focar
      aoTrocarTipo={aoTrocarTipo}
      aoEscolher={aoEscolher}
      aoFazerSelfie={aoFazerSelfie}
    />
  );
  const { rerender } = render(tela({ tipo, frente, verso, aviso }));
  return {
    aoTrocarTipo,
    aoEscolher,
    aoFazerSelfie,
    trocar: (opcoes: Opcoes) => {
      rerender(tela(opcoes));
    },
  };
}

/** Uma promessa que o teste resolve quando quiser, para ordenar as reduções. */
function adiada<T>() {
  let resolver: (valor: T) => void = () => undefined;
  const promessa = new Promise<T>((r) => {
    resolver = r;
  });
  return { promessa, resolver };
}

function campo(rotulo: RegExp): HTMLInputElement {
  return screen.getByLabelText<HTMLInputElement>(rotulo);
}

afterEach(() => {
  fotos.reduzirFoto.mockReset();
  fotos.desenharPrevia.mockClear();
});

describe("EnvioDeDocumento", () => {
  it("tituloRecebeOFoco", () => {
    abrir();

    expect(screen.getByRole("heading", { level: 2, name: TEXTOS.titulo })).toHaveFocus();
  });

  it("mencionaOParceiroEQueAsImagensNaoFicam", () => {
    abrir();

    expect(screen.getByText(TEXTOS.texto)).toBeInTheDocument();
    expect(TEXTOS.texto).toContain("Nosso parceiro de verificação, a Amazon Web Services (AWS)");
    expect(TEXTOS.texto).toContain("A AWS não guarda as imagens");
    expect(TEXTOS.texto).not.toContain("Didit");
  });

  it("quemNaoTemODocumentoEscreveParaOEncarregado", () => {
    abrir();

    expect(screen.getByText(/Não tem um desses documentos\?/)).toBeInTheDocument();
    expect(screen.getByRole("link", { name: "encarregado@duora.test" })).toHaveAttribute(
      "href",
      "mailto:encarregado@duora.test",
    );
  });

  it("mostraSeletorDeTipoComPassaportePadrao", () => {
    abrir();

    expect(screen.getByRole("group", { name: TEXTOS.tipoLegenda })).toBeInTheDocument();
    expect(screen.getByRole("radio", { name: "Passaporte (1 foto)" })).toBeChecked();
    expect(screen.getByRole("radio", { name: "RG, CNH ou identidade (frente e verso)" })).not.toBeChecked();
  });

  it("passaporteMostraUmCampoSemVerso", () => {
    abrir({ tipo: "PASSAPORTE" });

    expect(campo(/Página da foto do passaporte/)).toBeInTheDocument();
    expect(screen.queryByLabelText(/Frente do documento/)).not.toBeInTheDocument();
    expect(screen.queryByLabelText(/Verso do documento/)).not.toBeInTheDocument();
  });

  it("identidadeMostraFrenteEVerso", () => {
    abrir({ tipo: "IDENTIDADE" });

    expect(campo(/Frente do documento/)).toBeInTheDocument();
    expect(campo(/Verso do documento/)).toBeInTheDocument();
    expect(screen.queryByLabelText(/Página da foto do passaporte/)).not.toBeInTheDocument();
  });

  it("trocarTipoChamaCallbackELimpaErroAnterior", async () => {
    const usuario = userEvent.setup();
    fotos.reduzirFoto.mockRejectedValueOnce(new Error("FOTO_ILEGIVEL"));
    const { aoTrocarTipo, trocar } = abrir({ tipo: "PASSAPORTE" });

    await usuario.upload(campo(/Página da foto do passaporte/), ARQUIVO);
    expect(await screen.findByText(TEXTOS.fotoIlegivel)).toBeInTheDocument();

    await usuario.click(screen.getByRole("radio", { name: "RG, CNH ou identidade (frente e verso)" }));
    expect(aoTrocarTipo).toHaveBeenCalledWith("IDENTIDADE");

    trocar({ tipo: "IDENTIDADE" });
    expect(screen.queryByText(TEXTOS.fotoIlegivel)).not.toBeInTheDocument();
    expect(campo(/Frente do documento/)).not.toHaveAttribute("aria-invalid");
  });

  it("inputsAceitamJpegPngComCameraTraseira", () => {
    abrir({ tipo: "IDENTIDADE" });

    for (const rotulo of [/Frente do documento/, /Verso do documento/]) {
      const entrada = campo(rotulo);
      expect(entrada).toHaveAttribute("type", "file");
      expect(entrada).toHaveAttribute("accept", "image/jpeg,image/png");
      expect(entrada).toHaveAttribute("capture", "environment");
      expect(entrada).toHaveAccessibleDescription(expect.stringContaining(TEXTOS.dica));
    }
  });

  it("passaporteExigeUmaFotoParaFazerSelfie", async () => {
    const usuario = userEvent.setup();
    const { aoFazerSelfie } = abrir({ tipo: "PASSAPORTE" });

    const botao = screen.getByRole("button", { name: TEXTOS.fazerSelfie });
    await usuario.click(botao);

    expect(botao).toHaveAttribute("aria-disabled", "true");
    expect(botao).toHaveAccessibleDescription(TEXTOS.faltaPassaporte);
    expect(aoFazerSelfie).not.toHaveBeenCalled();
  });

  it("passaporteHabilitaSelfieComFrente", async () => {
    const usuario = userEvent.setup();
    const { aoFazerSelfie } = abrir({ tipo: "PASSAPORTE", frente: FRENTE });

    const botao = screen.getByRole("button", { name: TEXTOS.fazerSelfie });
    await usuario.click(botao);

    expect(botao).not.toHaveAttribute("aria-disabled");
    expect(botao).toHaveAccessibleDescription(TEXTOS.dicaDoEnvio);
    expect(aoFazerSelfie).toHaveBeenCalledTimes(1);
  });

  it("fazerSelfieIndisponivelSemAsDuasFotosNaIdentidade", async () => {
    const usuario = userEvent.setup();
    const { aoFazerSelfie } = abrir({ tipo: "IDENTIDADE", frente: FRENTE });

    const botao = screen.getByRole("button", { name: TEXTOS.fazerSelfie });
    await usuario.click(botao);

    expect(botao).toHaveAttribute("aria-disabled", "true");
    expect(botao).toHaveAccessibleDescription(TEXTOS.faltamFotos);
    expect(aoFazerSelfie).not.toHaveBeenCalled();
  });

  it("comAsDuasFotosFazASelfie", async () => {
    const usuario = userEvent.setup();
    const { aoFazerSelfie } = abrir({ tipo: "IDENTIDADE", frente: FRENTE, verso: VERSO });

    const botao = screen.getByRole("button", { name: TEXTOS.fazerSelfie });
    await usuario.click(botao);

    expect(botao).not.toHaveAttribute("aria-disabled");
    expect(botao).toHaveAccessibleDescription(TEXTOS.dicaDoEnvio);
    expect(aoFazerSelfie).toHaveBeenCalledTimes(1);
  });

  it("fotoEscolhidaSobeReduzida", async () => {
    const usuario = userEvent.setup();
    const reduzida = new Blob(["reduzida"], { type: "image/jpeg" });
    fotos.reduzirFoto.mockResolvedValue(reduzida);
    const { aoEscolher } = abrir({ tipo: "PASSAPORTE" });

    await usuario.upload(campo(/Página da foto do passaporte/), ARQUIVO);

    expect(fotos.reduzirFoto).toHaveBeenCalledWith(ARQUIVO);
    expect(aoEscolher).toHaveBeenCalledWith("frente", reduzida);
  });

  it("fotoEscolhidaTrocaOBotaoEMostraAPrevia", () => {
    const criarUrl = vi.spyOn(URL, "createObjectURL");
    abrir({ tipo: "IDENTIDADE", frente: FRENTE });

    expect(campo(/Frente do documento/)).toHaveAccessibleName(`Frente do documento ${TEXTOS.trocarFoto}`);
    expect(campo(/Verso do documento/)).toHaveAccessibleName(`Verso do documento ${TEXTOS.escolherFoto}`);
    expect(fotos.desenharPrevia).toHaveBeenCalledWith(expect.any(HTMLCanvasElement), FRENTE, expect.any(AbortSignal));
    expect(document.querySelector("canvas")).toHaveAttribute("aria-hidden", "true");
    expect(criarUrl).not.toHaveBeenCalled();
    criarUrl.mockRestore();
  });

  it("previaAntigaDesisteQuandoAFotoTroca", () => {
    const { trocar } = abrir({ tipo: "PASSAPORTE", frente: FRENTE });

    trocar({ tipo: "PASSAPORTE", frente: VERSO });

    const [primeira, segunda] = fotos.desenharPrevia.mock.calls;
    expect(primeira?.[2].aborted).toBe(true);
    expect(segunda?.[1]).toBe(VERSO);
    expect(segunda?.[2].aborted).toBe(false);
  });

  it("escolhaAntigaNaoVenceAEscolhaNova", async () => {
    const usuario = userEvent.setup();
    const antiga = adiada<Blob>();
    const nova = adiada<Blob>();
    fotos.reduzirFoto.mockReturnValueOnce(antiga.promessa).mockReturnValueOnce(nova.promessa);
    const { aoEscolher } = abrir({ tipo: "PASSAPORTE" });

    const entrada = campo(/Página da foto do passaporte/);
    await usuario.upload(entrada, ARQUIVO);
    await usuario.upload(entrada, ARQUIVO);
    await act(async () => {
      nova.resolver(VERSO);
      antiga.resolver(FRENTE);
      await Promise.resolve();
    });

    expect(aoEscolher).toHaveBeenCalledTimes(1);
    expect(aoEscolher).toHaveBeenCalledWith("frente", VERSO);
  });

  it("fotoIlegivelMostraErroNoCampo", async () => {
    const usuario = userEvent.setup();
    fotos.reduzirFoto.mockRejectedValue(new Error("FOTO_ILEGIVEL"));
    const { aoEscolher } = abrir({ tipo: "IDENTIDADE", frente: FRENTE });

    const entrada = campo(/Frente do documento/);
    await usuario.upload(entrada, ARQUIVO);

    expect(await screen.findByRole("alert")).toHaveTextContent(TEXTOS.fotoIlegivel);
    expect(entrada).toHaveAttribute("aria-invalid", "true");
    expect(entrada).toHaveAccessibleDescription(expect.stringContaining(TEXTOS.fotoIlegivel));
    expect(aoEscolher).toHaveBeenCalledWith("frente", null);
  });

  it("fotoBoaDepoisDaIlegivelLimpaOErro", async () => {
    const usuario = userEvent.setup();
    fotos.reduzirFoto.mockRejectedValueOnce(new Error("FOTO_ILEGIVEL")).mockResolvedValueOnce(FRENTE);
    abrir({ tipo: "PASSAPORTE" });

    const entrada = campo(/Página da foto do passaporte/);
    await usuario.upload(entrada, ARQUIVO);
    await screen.findByText(TEXTOS.fotoIlegivel);
    await usuario.upload(entrada, ARQUIVO);

    expect(screen.queryByText(TEXTOS.fotoIlegivel)).not.toBeInTheDocument();
    expect(entrada).not.toHaveAttribute("aria-invalid");
  });

  it("naoLeuMostraOsEnviosRestantes", () => {
    abrir({ aviso: "naoLeu", envios: 1 });

    expect(screen.getByRole("alert")).toHaveTextContent(TEXTOS.naoLeu);
    expect(screen.getByText("Envios restantes hoje: 1")).toBeInTheDocument();
  });

  it.each<[AvisoDoDocumento, string]>([
    ["selfieVenceu", TEXTOS.selfieVenceu],
    ["selfieNaoDeuCerto", TEXTOS.selfieNaoDeuCerto],
    ["fotosIlegiveis", TEXTOS.fotosIlegiveis],
    ["fotosGrandes", TEXTOS.fotosGrandes],
  ])("aviso %s vem como alerta", (aviso, texto) => {
    abrir({ aviso });

    expect(screen.getByRole("alert")).toHaveTextContent(texto);
  });
});
