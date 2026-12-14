# Media Studio (workspace offline)

Este diretório é um **workspace offline** para geração, composição e edição de mídia audiovisual (imagens, áudio e vídeo). Ele **nunca** entra no bundle do Vite, no JAR do Spring Boot nem na imagem Docker de produção.

## O que é versionado vs. ignorado

- **Versionado no Git:**
  - `scripts/`: scripts de geração, conversão e preparação de mídia;
  - `manifests/`: manifestos de execução e registro de custos (ex.: [`manifesto-exemplo.json`](manifests/manifesto-exemplo.json));
  - templates e composições editáveis em texto (sem binários pesados ou credenciais).
- **Ignorado pelo Git e pelo Docker:**
  - `raw/`, `out/` e `renders/` (saídas brutas, intermediárias e renders finais);
  - `node_modules/` (em `media-studio/` e subpastas);
  - `.env*` (variáveis locais);
  - `.hyperframes/` e `**/.hyperframes/` (cache de render/frames).

## Regras operacionais

1. **Portão financeiro obrigatório:** antes de executar qualquer chamada paga de IA/mídia, registre e aprove o orçamento teto (`orcamento_teto_usd` e `aprovado_por`) e mantenha `execucoes` atualizadas com `response_id`, `modelo`, `duracao_ou_resolucao`, `custo_estimado_usd` e `custo_real_usd`.
2. **Documentação de referência:** siga os fluxos, limites e padrões descritos em [`docs/MEDIA_PIPELINE.md`](../docs/MEDIA_PIPELINE.md).
3. **Higiene antes de `gitleaks` e commit:** remova diretórios temporários de cache `.hyperframes/` (e verifique artefatos em `raw/`, `out/`, `renders/`) antes de rodar `gitleaks` ou commitar. Nunca grave chaves de API, segredos ou caminhos absolutos locais nos arquivos versionados.
