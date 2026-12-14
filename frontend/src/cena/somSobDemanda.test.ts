import { afterEach, beforeEach, describe, expect, it, vi } from "vitest";
import type { CenarioFront } from "../cenario/tipos";
import { cenarioDaPraia } from "../teste/cenarioDaPraia";
import { cenarioDoTerraco } from "../teste/cenarioDoTerraco";
import type { Som } from "./som";
import { criarSomSobDemanda } from "./somSobDemanda";

class ContextoAudioFalso {
  static instancias: ContextoAudioFalso[] = [];
  resumes = 0;
  suspends = 0;

  constructor() {
    ContextoAudioFalso.instancias.push(this);
  }

  resume(): Promise<void> {
    this.resumes += 1;
    return Promise.resolve();
  }

  suspend(): Promise<void> {
    this.suspends += 1;
    return Promise.resolve();
  }
}

interface SomEspia extends Som {
  definir: ReturnType<typeof vi.fn<(ligado: boolean) => void>>;
  definirCenario: ReturnType<typeof vi.fn<(c: CenarioFront) => void>>;
  evento: ReturnType<typeof vi.fn<() => void>>;
  meteoro: ReturnType<typeof vi.fn<() => void>>;
  revelacao: ReturnType<typeof vi.fn<() => void>>;
  notas: ReturnType<typeof vi.fn<(url: string, volume: number) => void>>;
  desbloquear: ReturnType<typeof vi.fn<() => void>>;
}

function criarSomEspia(): SomEspia {
  return {
    definir: vi.fn<(ligado: boolean) => void>(),
    definirCenario: vi.fn<(c: CenarioFront) => void>(),
    evento: vi.fn<() => void>(),
    meteoro: vi.fn<() => void>(),
    revelacao: vi.fn<() => void>(),
    notas: vi.fn<(url: string, volume: number) => void>(),
    desbloquear: vi.fn<() => void>(),
  };
}

function promessaControlada<T>() {
  let resolver!: (valor: T) => void;
  let rejeitar!: (erro: unknown) => void;
  const promise = new Promise<T>((res, rej) => {
    resolver = res;
    rejeitar = rej;
  });
  return { promise, resolver, rejeitar };
}

describe("criarSomSobDemanda", () => {
  beforeEach(() => {
    ContextoAudioFalso.instancias = [];
    vi.stubGlobal("AudioContext", ContextoAudioFalso);
  });

  afterEach(() => {
    vi.unstubAllGlobals();
    vi.restoreAllMocks();
  });

  it("não carrega o módulo na criação, com som desligado ou ao trocar cenário ou eventos ociosos", () => {
    const carregarModulo = vi.fn<() => Promise<{ criarSom: (c: CenarioFront, ctx?: AudioContext | null) => Som }>>();
    const som = criarSomSobDemanda(cenarioDoTerraco(), carregarModulo);

    som.definir(false);
    som.definirCenario?.(cenarioDaPraia());
    som.evento();
    som.meteoro();
    som.revelacao();

    expect(carregarModulo).not.toHaveBeenCalled();
    expect(ContextoAudioFalso.instancias).toHaveLength(0);
  });

  it("em desbloquear e definir(true) cria e retoma AudioContext sincronamente e repassa ao criarSom", async () => {
    const diferida = promessaControlada<{ criarSom: (c: CenarioFront, ctx?: AudioContext | null) => Som }>();
    const espia = criarSomEspia();
    const fabrica = vi.fn((_c: CenarioFront, _ctx?: AudioContext | null) => espia);
    const carregarModulo = vi.fn(() => diferida.promise);
    const som = criarSomSobDemanda(cenarioDoTerraco(), carregarModulo);

    som.desbloquear();
    expect(ContextoAudioFalso.instancias).toHaveLength(1);
    expect(ContextoAudioFalso.instancias[0]?.resumes).toBe(1);
    expect(carregarModulo).not.toHaveBeenCalled();

    som.definir(true);
    expect(ContextoAudioFalso.instancias).toHaveLength(1);
    expect(ContextoAudioFalso.instancias[0]?.resumes).toBe(2);
    expect(carregarModulo).toHaveBeenCalledOnce();

    diferida.resolver({ criarSom: fabrica });
    await vi.waitFor(() => {
      expect(fabrica).toHaveBeenCalledOnce();
    });
    expect(fabrica.mock.calls[0]?.[1]).toBe(ContextoAudioFalso.instancias[0]);
    expect(espia.definir).toHaveBeenCalledWith(true);
  });

  it("usa o cenário mais recente se definirCenario ocorrer antes de o módulo carregar", async () => {
    const diferida = promessaControlada<{ criarSom: (c: CenarioFront, ctx?: AudioContext | null) => Som }>();
    const espia = criarSomEspia();
    const fabrica = vi.fn((_c: CenarioFront, _ctx?: AudioContext | null) => espia);
    const som = criarSomSobDemanda(cenarioDoTerraco(), () => diferida.promise);
    const praia = cenarioDaPraia();

    som.definir(true);
    som.definirCenario?.(praia);

    diferida.resolver({ criarSom: fabrica });
    await vi.waitFor(() => {
      expect(fabrica).toHaveBeenCalledWith(praia, ContextoAudioFalso.instancias[0]);
    });
  });

  it("não liga o som ao concluir o carregamento se definir(false) foi chamado antes", async () => {
    const diferida = promessaControlada<{ criarSom: (c: CenarioFront, ctx?: AudioContext | null) => Som }>();
    const espia = criarSomEspia();
    const fabrica = vi.fn((_c: CenarioFront, _ctx?: AudioContext | null) => espia);
    const som = criarSomSobDemanda(cenarioDoTerraco(), () => diferida.promise);

    som.definir(true);
    som.definir(false);

    diferida.resolver({ criarSom: fabrica });
    await vi.waitFor(() => {
      expect(fabrica).toHaveBeenCalledOnce();
    });
    expect(espia.definir).not.toHaveBeenCalledWith(true);
  });

  it("notas carrega sob demanda mesmo com som desligado e repassa url e volume", async () => {
    const espia = criarSomEspia();
    const carregarModulo = vi.fn(() =>
      Promise.resolve({
        criarSom: () => espia,
      }),
    );
    const som = criarSomSobDemanda(cenarioDoTerraco(), carregarModulo);

    som.notas("/assets/cenarios/terraco/audio/radio-notas.mp3", 0.7);

    expect(ContextoAudioFalso.instancias).toHaveLength(1);
    expect(ContextoAudioFalso.instancias[0]?.resumes).toBe(1);
    await vi.waitFor(() => {
      expect(espia.notas).toHaveBeenCalledWith("/assets/cenarios/terraco/audio/radio-notas.mp3", 0.7);
    });
    expect(espia.definir).not.toHaveBeenCalledWith(true);
  });

  it("falha em silêncio se o carregamento rejeitar e permite tentar de novo depois", async () => {
    const primeira = promessaControlada<{ criarSom: (c: CenarioFront, ctx?: AudioContext | null) => Som }>();
    const espia = criarSomEspia();
    const carregarModulo = vi
      .fn<() => Promise<{ criarSom: (c: CenarioFront, ctx?: AudioContext | null) => Som }>>()
      .mockReturnValueOnce(primeira.promise)
      .mockResolvedValueOnce({ criarSom: () => espia });
    const som = criarSomSobDemanda(cenarioDoTerraco(), carregarModulo);

    som.definir(true);
    primeira.rejeitar(new Error("offline"));
    await Promise.resolve();
    await Promise.resolve();

    som.definir(true);
    await vi.waitFor(() => {
      expect(espia.definir).toHaveBeenCalledWith(true);
    });
    expect(carregarModulo).toHaveBeenCalledTimes(2);
  });

  it("em desbloquear com som desligado retoma no gesto e suspende em seguida sem vazar contexto ativo", async () => {
    const carregarModulo = vi.fn<() => Promise<{ criarSom: (c: CenarioFront, ctx?: AudioContext | null) => Som }>>();
    const som = criarSomSobDemanda(cenarioDoTerraco(), carregarModulo);

    som.desbloquear();

    expect(ContextoAudioFalso.instancias).toHaveLength(1);
    expect(ContextoAudioFalso.instancias[0]?.resumes).toBe(1);
    await vi.waitFor(() => {
      expect(ContextoAudioFalso.instancias[0]?.suspends).toBe(1);
    });
    expect(carregarModulo).not.toHaveBeenCalled();
  });

  it("suspende o contexto ao carregar se definir(false) foi chamado antes de resolver", async () => {
    const diferida = promessaControlada<{ criarSom: (c: CenarioFront, ctx?: AudioContext | null) => Som }>();
    const espia = criarSomEspia();
    const som = criarSomSobDemanda(cenarioDoTerraco(), () => diferida.promise);

    som.definir(true);
    som.definir(false);

    diferida.resolver({ criarSom: () => espia });
    await vi.waitFor(() => {
      expect(ContextoAudioFalso.instancias[0]?.suspends).toBe(1);
    });
    expect(espia.definir).not.toHaveBeenCalledWith(true);
  });

  it("enfileira evento, meteoro e revelacao durante o carregamento e ignora se desligar antes", async () => {
    const diferida = promessaControlada<{ criarSom: (c: CenarioFront, ctx?: AudioContext | null) => Som }>();
    const espia = criarSomEspia();
    const som = criarSomSobDemanda(cenarioDoTerraco(), () => diferida.promise);

    som.definir(true);
    som.evento();
    som.meteoro();
    som.revelacao();

    diferida.resolver({ criarSom: () => espia });
    await vi.waitFor(() => {
      expect(espia.revelacao).toHaveBeenCalledOnce();
    });
    expect(espia.evento).toHaveBeenCalledOnce();
    expect(espia.meteoro).toHaveBeenCalledOnce();

    const segunda = promessaControlada<{ criarSom: (c: CenarioFront, ctx?: AudioContext | null) => Som }>();
    const espia2 = criarSomEspia();
    const som2 = criarSomSobDemanda(cenarioDoTerraco(), () => segunda.promise);
    som2.definir(true);
    som2.evento();
    som2.definir(false);
    segunda.resolver({ criarSom: () => espia2 });

    await vi.waitFor(() => {
      expect(ContextoAudioFalso.instancias[1]?.suspends).toBe(1);
    });
    expect(espia2.evento).not.toHaveBeenCalled();
  });
});
