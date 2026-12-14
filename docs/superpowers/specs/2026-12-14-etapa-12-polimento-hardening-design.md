# Design — Etapa 12: Polimento & Hardening Pós-Piloto

**Data:** 2026-12-14  
**Base:** `main` em `3b65d0578`  
**Entrega:** PR #27 (executado em 3 frentes paralelas via `/swarm` em `Gemini 4 Hydrogen High`, `workspace: "share"`, arquivos disjuntos).

## Objetivo
Fechar os débitos concretos das revisões do piloto aberto (domínio `piloto`, acessibilidade WCAG 2.2 AA em `FeedbackTela` e painel admin, batch `unnest` em PostgreSQL 18 e hardening Docker/Spring Security) sem alterar a tela inicial (`/`) nem os cenários 3D, preservando as 34 referências visuais e o teto de JS inicial (`<= 102.400 B` gzip).

## Escopo
1. **Engenharia / Código (`engenharia-e12`):**
   - Mover `somar(Totais, Totais)` de `MetricasAdminController` para `Totais#somar(Totais)` (domínio puro + `TotaisTest`).
   - Alinhar alertas de `CriterioDeSucesso` aos limiares reais de `LimiaresDoCriterio` (formatando percentuais sem depender de locale, preservando `"5%"` e `"90%"` no padrão).
   - Remover header morto `"X-Duora-Origem": "1"` de `frontend/src/admin/api.ts` e seus testes (`DenunciaTela.test.tsx`, `FotosTela.test.tsx`), mantendo `X-Duora: 1`.
2. **UI / Design / Acessibilidade (`ui-design-e12`):**
   - `FeedbackTela.tsx`: `aria-live="polite"` no contador somente a partir de `450/500` caracteres (`LIMIAR_AVISO_CONTADOR = 450`) + contraste/indicador explícito compatível com `forced-colors` no `radiogroup`.
   - Painel admin (`LayoutAdmin`, `PilotoTela`, `MetricasTela`, `CartaoDoCriterio`, `TabelaDeMetricas`): `tabIndex={-1}` em `#conteudo-admin` para foco real via skip-link, fechamento do menu mobile com `Escape` devolvendo foco ao botão `Menu`, suporte `@media (forced-colors: active)`, tabela rolável acessível (`tabIndex={0}` + `aria-label`) sem overflow horizontal em `390×844`, e extensão de `AxePilotoIT`.
3. **Dados / PostgreSQL 18 / Segurança (`dados-seguranca-e12`):**
   - Reescrever `RepositorioDeMetricasJdbc#gravar` de loop de `N` upserts para 1 instrução batch com `unnest(:nomes::text[], :valores::bigint[])` (validada com Testcontainers PG18 + `EXPLAIN`).
   - Auditar índices das consultas do piloto (`metrica_diaria`, `feedback_encontro`, `denuncia`); adicionar `V147__indices_consulta_piloto.sql` expand-only (`create index if not exists`) somente se `EXPLAIN` comprovar benefício real.
   - Endurecer `Dockerfile` (permissões restritas em `/app` e `/app/app.jar`, preservando `libvips >= 8.15`, `UID 10001`, `/dados/imagens` gravável por `duora` e `HEALTHCHECK`), adicionar regressão em `MesmaOrigemTest` provando bloqueio de `X-Duora-Origem` sem `X-Duora: 1`, e conferir `shellcheck -S style`.

## Não-metas
- Alterar pixels de `/` ou dos cenários 3D `terraco`/`praia`.
- Alterar capacidade do piloto em produção ou mexer na VPS fora de conferência read-only.
