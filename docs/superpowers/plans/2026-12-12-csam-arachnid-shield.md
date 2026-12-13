# Plano de Implementação — Detecção de CSAM (Arachnid Shield)

> **Spec:** [2026-12-12-csam-arachnid-shield-design.md](../specs/2026-12-12-csam-arachnid-shield-design.md)
> **Método:** TDD estrito em 4 frentes paralelas (`/swarm`, `workspace: "share"`), integração na branch `csam-arachnid-shield`, verificação completa e 3 revisões (`/code-review`, `/design-critique`, `/security-review`).

## Global Constraints
- ArchUnit (`RegrasDeArquiteturaTest`), `duora.idioma.estrito=true`, `ConfiguracaoDeProdTest`, `ConteudoLegalTest` (`<= 1.300` palavras), `-Xlint:all -Werror`, Spotless (`google-java-format`), zero `skip`.
- Mac 16 GB RAM: apenas 1 comando pesado por vez (Maven/Docker/Playwright).

## Contratos base (commit inicial)
- `csam/VerificacaoDeCsam.java`
- `csam/RespostaACsam.java`
- `csam/ConfiguracaoCsam.java`
- `csam/infra/SemVerificacaoDeCsam.java`
- `moderacao/dominio/OrigemCasoAbuso.java` (`+ HASH_CSAM`)

## Frentes paralelas
1. **Frente 1 (`csam-motor`):** `HashPdq`, `VerificacaoDeCsamArachnid`, `CsamConfig`, `GuardaCsam`, `application.properties`, `application-prod.properties`, `ConfiguracaoDeProdTest` e testes unitários/HTTP em `csam/`.
2. **Frente 2 (`csam-moderacao`):** `V146__caso_abuso_automatico.sql`, `CasosDeAbusoInfantil.abrirAutomatico`, `RespostaACsamDeModeracao`, `RepositorioDeCasosAbuso*`, `CasoDeAbusoResumo/Detalhe`, `CasosAdminController` e testes de integração/API.
3. **Frente 3 (`csam-fluxos`):** `TriagemDeFoto`, `EnvioDeFoto`, `ImagensDoEncontro` (CSAM antes do Rekognition + fail-closed de `INDISPONIVEL`), `mensagens-en.properties` e testes unitários/API em `perfil/` e `chat/`.
4. **Frente 4 (`csam-legal-ui`):** `legal/{privacidade.md,en/privacidade.md}`, `ConteudoLegalTest`, `frontend/src/admin/{api.ts,CasosTela.tsx,CasoTela.tsx,CasosTela.test.tsx,CasoTela.test.tsx}`.

## Integração e Gate
- Mesclar as 4 frentes na `csam-arachnid-shield`, adicionar cobertura E2E em `CasoDeAbusoInfantilIT`.
- Rodar sequencialmente: `./mvnw -q verify` → front tests/lint → instalar navegadores Playwright → `./mvnw -q -Pe2e verify`.
- Abrir PR via `gh`, rodar as 3 revisões, corrigir achados, aguardar CI verde e mesclar na `main`.
- Conferir produção (`meetduora.com` 200, Flyway 146, logs sem WARN/ERROR, `cadastro.aberto=false`) e atualizar handoff.
