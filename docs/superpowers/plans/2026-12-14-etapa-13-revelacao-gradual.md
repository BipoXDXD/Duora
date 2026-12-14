# Plano de Implementação — Etapa 13: Revelação Gradual da Foto no Encontro

**Spec:** `docs/superpowers/specs/2026-12-14-etapa-13-revelacao-gradual-design.md`  
**Execução:** Passo 0 de contrato + 3 frentes paralelas via `/swarm` (`gemini-4-hydrogen-high`, `workspace: "share"`, arquivos disjuntos).

## Passo 0 (contrato base)
- `Variante.SUAVE`, `NivelDeAcesso.SUAVE`, `UrlDaFoto.suave`, `RelacaoParaFoto#revelacaoGradualAtivaEntre`, `ExperimentoDeRevelacaoFoto` e tipos TS em `frontend/src/dominio/visao.ts`.

## Frente 1 — `dados-seguranca-e13`
- Migration `V148__revelacao_gradual_piloto.sql` (`configuracao_piloto.revelacao_gradual_ativa boolean not null default false`) + atualização `AplicacoesDeTeste` (`148`).
- `RepositorioDeConfiguracao`, `RepositorioDeConfiguracaoJdbc`, `EstadoDoPiloto`, `ConfiguracaoDoPiloto` (implementa `ExperimentoDeRevelacaoFoto`), `PilotoAdminController` (`PUT /api/admin/piloto/revelacao-gradual`), `Auditoria`.
- `ImagemProcessada`, `ProcessadorDeImagem`, `ProcessadorDeImagemVips` (`suave` `80px -> 400px`, `σ = 2.5` + `gerarSuave` lazy), `ArmazemDeImagens`, `ArmazemEmDisco` (`guardarVariante` atômico `0600`), `AcessoAFotoPadrao`, `FotosDoPerfil`, `FotosController` (`Cache-Control: private, no-store`), `privacidade.md` e testes TDD.

## Frente 2 — `engenharia-e13`
- `encontro/dominio/{RetratoDoEncontro,RegrasDoEncontro}`, `RetratoGravado`, `persistencia/RetratoJson` (retrocompatível), `Encontro`, `Encontros`, `EncontroController` (`POST /api/encontro/revelacao-foto/consentimento`), `Pedidos`, `Visao`, `RelacaoDeEncontroParaFoto`, `frontend/src/api/cliente.ts`, `frontend/src/admin/api.ts` e testes TDD.

## Frente 3 — `ui-design-e13`
- `frontend/src/encontro/{FotoDoPar,RevelacaoDaFoto,CabecalhoDoEncontro,TelaDoEncontro,useEncontro,textos.pt,textos.en,textosDaConversa}`, `frontend/src/admin/PilotoTela.tsx`, `src/test/java/bipotheking/net/duora/e2e/RevelacaoDaFotoIT.java` e testes Vitest/Axe.
