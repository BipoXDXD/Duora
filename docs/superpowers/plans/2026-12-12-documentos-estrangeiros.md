# Plano — Etapa 2: Documentos de Identidade Estrangeiros

## Contratos Base (commit antes do `/swarm`)
- `TipoDeDocumento` (`PASSAPORTE`, `IDENTIDADE`, `exigeVerso()`).
- `ResultadoDoDocumento(boolean documentoAceito, List<LocalDate> datasDeNascimento, boolean rostoConfere)` com compatibilidade `dataDeNascimento()` / construtor de `Optional<LocalDate>`.
- `ConferenciaDeDocumento.conferir(TipoDeDocumento, Imagem, Optional<Imagem>, Imagem)`.
- Stubs compilando: `LeitorDeMrz`, `LeitorDeDataInternacional`.

## Frentes Paralelas (`/swarm`, 4 workers em `workspace: "share"`, TDD)
1. **`doc-parsers`**: `LeitorDeMrz` + `LeitorDeDataInternacional` + `LeitorDeMrzTest` + `LeitorDeDataInternacionalTest`.
2. **`doc-dominio-api`**: `DecisaoDeIdade` + `VerificacaoPorDocumento` + `DocumentoController` + `ConferenciaDeDocumentoFalsa` + testes de domínio/API/dublês.
3. **`doc-aws`**: `ConferenciaDeDocumentoAws` (`AnalyzeID` + MRZ + `AnalyzeDocument` fallback + `CompareFaces` frente/verso) + `TextractFalso` + `ConferenciaDeDocumentoAwsTest` + `VerificacaoAwsSmokeIT` + `docs/adr/0007-verificacao-de-idade.md` + `infra/README.md`.
4. **`doc-front-legal`**: `frontend/src/api/verificacao*`, `frontend/src/telas/verificacao/*`, `src/main/resources/legal/{,en/}privacidade.md`, `ConteudoLegalTest`.

## Integração e Entrega
- Merge das 4 frentes, limpeza dos workers/worktrees.
- E2E em `VerificacaoPagina` + `VerificacaoIT` (fluxo Passaporte 1 foto + fluxo Identidade 2 fotos + a11y).
- Gate local: `./mvnw -q spotless:apply -Pe2e verify` + zero skips + bundle JS inicial `<= 102400` bytes.
- PR #22 -> 3 revisões (`/code-review`, `/design-critique`, `/security-review`) -> correções com TDD -> CI verde -> merge -> conferência em produção -> atualização do handoff.
