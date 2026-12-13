# Detecção de CSAM (Arachnid Shield) e Fail-Closed em Imagens do Encontro

**Data:** 2026-12-12
**Status:** Aprovado

## Objetivo
Verificar todas as fotos enviadas (perfil e chat do encontro) contra a base de CSAM do **Arachnid Shield (C3P, Canadá)** enviando apenas hashes perceptuais **PDQ** (a imagem nunca sai do servidor), antes de chamar o Amazon Rekognition, e corrigir o defeito de `ImagensDoEncontro` que deixava imagens passarem quando a moderação retornava `INDISPONIVEL`.

## Decisões aprovadas
1. **Serviço:** Arachnid Shield (`POST /v1/pdq`), gratuito, recebendo apenas hashes PDQ (8 variações diédricas em Base64) com HTTP Basic Auth.
2. **Classificações que disparam o bloqueio completo:** `csam` e `harmful-abusive-material` (`test` apenas quando habilitado por propriedade para testes).
3. **Indisponibilidade (fail-closed):** falha no Arachnid Shield devolve HTTP `503 PROCESSAMENTO_INDISPONIVEL` tanto em fotos de perfil quanto no chat do encontro (não chama Rekognition e não envia para fila humana). Em `ImagensDoEncontro`, `INDISPONIVEL` do Rekognition também devolve `503 PROCESSAMENTO_INDISPONIVEL`.
4. **Resposta HTTP em correspondência CSAM:** preserva a imagem na categoria isolada `abuso`, suspende a conta imediatamente, abre caso automático (`origem = HASH_CSAM`, `criado_por = null`, `classificacao`) e responde `403 CONTA_INDISPONIVEL` genérico (nunca revela detecção de CSAM).
5. **Ativação em produção:** `application-prod.properties` sobe com `duora.imagens.csam.provedor=nenhum`, sobrescrito por `configtree:/run/segredos/` quando as credenciais do Shield forem colocadas na VPS. Quando `provedor=arachnid`, credenciais ausentes ou URL não-HTTPS derrubam o boot.

## Arquitetura
- Novo módulo `bipotheking.net.duora.csam`:
  - `VerificacaoDeCsam`: contrato de avaliação (`Limpa`, `Correspondencia`, `Indisponivel`).
  - `RespostaACsam`: porta implementada por `moderacao` para preservação, suspensão e abertura automática de caso.
  - `ConfiguracaoCsam`: propriedades `duora.imagens.csam.*` (sem segredo em `toString()`).
  - `csam/infra`: `HashPdq` (PDQ 256-bit em Java puro, 8 variações diédricas Base64), `VerificacaoDeCsamArachnid`, `SemVerificacaoDeCsam` e `GuardaCsam`.
- Migração `V146__caso_abuso_automatico.sql`: torna `caso_abuso_infantil.criado_por` anulável, inclui `'HASH_CSAM'` no `CHECK` de `origem` e adiciona coluna `classificacao`.
- Política de privacidade (PT e EN): descreve em linha concisa a comparação por hash matemático antes da publicação e cita o Arachnid Shield (C3P, Canadá) sem receber imagens.
- Painel Admin: exibe casos `HASH_CSAM` com rótulo legível e classificação, mantendo o formulário de abertura manual restrito a `ADMIN`, `CLOUDFLARE` e `DENUNCIA`.
