# Plano de Implementação — Etapa 12: Polimento & Hardening Pós-Piloto

**Spec:** `docs/superpowers/specs/2026-12-14-etapa-12-polimento-hardening-design.md`  
**Execução:** 3 frentes paralelas via `/swarm` (`gemini-4-hydrogen-high`, `workspace: "share"`, arquivos disjuntos).

## Frente 1 — `engenharia-e12`
- **Arquivos:** `Totais.java`, `CriterioDeSucesso.java`, `MetricasAdminController.java`, `TotaisTest.java`, `CriterioDeSucessoTest.java`, `frontend/src/admin/api.ts`, `frontend/src/admin/DenunciaTela.test.tsx`, `frontend/src/admin/FotosTela.test.tsx`.
- **TDD:** RED → GREEN para `Totais#somar(Totais)`, alertas parametrizados em `CriterioDeSucesso`, e remoção do header morto `"X-Duora-Origem"` em `admin/api.ts`.

## Frente 2 — `ui-design-e12`
- **Arquivos:** `frontend/src/piloto/FeedbackTela.tsx`, `FeedbackTela.test.tsx`, `frontend/src/admin/LayoutAdmin.tsx`, `LayoutAdmin.test.tsx`, `PilotoTela.tsx`, `PilotoTela.test.tsx`, `MetricasTela.tsx`, `MetricasTela.test.tsx`, `CartaoDoCriterio.tsx`, `CartaoDoCriterio.test.tsx`, `TabelaDeMetricas.tsx`, `src/test/java/bipotheking/net/duora/e2e/AxePilotoIT.java`.
- **TDD:** RED → GREEN para contador `aria-live` condicional (`>= 450`), skip-link `#conteudo-admin` (`tabIndex={-1}`), `Escape` no menu mobile, `forced-colors`, responsividade `390×844` e `AxePilotoIT`.

## Frente 3 — `dados-seguranca-e12`
- **Arquivos:** `RepositorioDeMetricasJdbc.java`, `RepositorioDeMetricasJdbcTest.java`, `MesmaOrigemTest.java`, `Dockerfile`, `scripts/ci/checar-imagem.sh`, opcional `V147__indices_consulta_piloto.sql` (apenas se comprovado por `EXPLAIN`).
- **TDD:** RED → GREEN para batch `unnest` (mapa vazio + upsert em lote + `EXPLAIN` PG18), regressão CSRF `MesmaOrigem` sem `X-Duora: 1` e hardening `Dockerfile`.

## Gates & Revisão
- `gitleaks`, `docker build` + `checar-imagem.sh`, `./mvnw clean` + `./mvnw -q spotless:apply -Pe2e verify` + `conferir-relatorios-junit.py` (0 skips) + JS inicial `<= 102.400 B` + `./mvnw -B -Pvisual verify` (34/34).
- 3 revisões paralelas no `/swarm` (`gemini-4-hydrogen-high`, `workspace: "inherit"`): `/code-review`, `/design-critique`, `/security-review`.
- CI 8/8 verde → merge na `main` → conferência read-only em produção (`ssh stillon`).
