# Design — Etapa 13: Experimento de Revelação Gradual da Foto no Encontro

**Data:** 2026-12-14  
**Base:** `main` em `23e9d41d8` (pós-PR #27 / Flyway `V147`)  
**Entrega:** PR #28 (Passo 0 de contrato + 3 frentes paralelas via `/swarm` em `Gemini 4 Hydrogen High`, `workspace: "share"`, arquivos disjuntos).

## Objetivo
Implementar o experimento de piloto (`2026-11-21-duora-social-design.md`, linha 91): reduzir o desfoque da foto do par durante o encontro após um marco de cooperação, exclusivamente com consentimento explícito e revogável de ambos, mantendo a foto nítida (`1600 px`) restrita à conexão mútua.

## Decisões fechadas
1. **1 nível intermediário seguro gerado no servidor (`libvips`):**
   - `BORRADA` (`32 px` → `400 px`, `σ = 6`), **`SUAVE`** (`80 px` → `400 px`, `σ = 2.5`, WebP q88 sem metadados, permissão `0600`, rename atômico), `NITIDA` (`1600 px`, exclusiva da conexão). Nunca blur CSS sobre a foto nítida.
2. **Fotos existentes + controle operacional:**
   - Upload novo gera `nitida`, `borrada` e `suave`. Fotos antigas derivam `-suave.webp` sob demanda a partir de `-nitida.webp` com rename atômico `0600` (fallback seguro para `BORRADA` em caso de indisponibilidade).
   - Toggle vivo em `configuracao_piloto.revelacao_gradual_ativa` (migration `V148`, padrão `false`, controlável em `/admin/piloto` com registro em `acao_admin`).
   - `GET /api/fotos/{id}/suave` responde sempre `Cache-Control: private, no-store`; toda recusa devolve `404 FOTO_INEXISTENTE`.
3. **Consentimento mútuo + marco de cooperação:**
   - `consentimentoDeRevelacaoFoto` (`Set<Assento>`) no estado do encontro (JSONB retrocompatível em `RetratoJson`), via `POST /api/encontro/revelacao-foto/consentimento` (`{ "aceito": boolean }`).
   - Marco: ambos os assentos (`A` e `B`) colocaram ao menos 1 peça cada na composição.
   - Revogação, saída, encerramento, bloqueio ou desligamento do toggle no admin rebaixa imediatamente para `BORRADA`/`NENHUM`.
