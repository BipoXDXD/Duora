# Media Studio (workspace offline)

Este diretório é um **workspace offline** para geração, composição e edição de mídia audiovisual (imagens, áudio e vídeo). Ele **nunca** entra no bundle do Vite, no JAR do Spring Boot nem na imagem Docker de produção.

## O que é versionado vs. ignorado

- **Versionado no Git:**
  - `scripts/`: scripts de geração, conversão e preparação de mídia;
  - `manifests/`: manifestos de execução e registro de custos (ex.: [`manifesto-exemplo.json`](manifests/manifesto-exemplo.json));
  - `prompts/`: prompts versionáveis por cena/campanha;
  - `compositions/`: templates e composições editáveis em texto (HTML/CSS/GSAP, sem binários pesados ou credenciais — mantenha mídia bruta/renderizada fora do Git em `raw/`, `renders/` e `out/`).
- **Ignorado pelo Git e pelo Docker:**
  - `raw/`, `out/` e `renders/` (na raiz de `media-studio/` e em subpastas) e binários de mídia gerados (`.mp4`, `.mov`, `.wav`, `.mp3`, `.png`, `.webp`);
  - `node_modules/` (em `media-studio/` e subpastas);
  - `.env*` (na raiz de `media-studio/` e em subpastas);
  - `.hyperframes/` e `**/.hyperframes/` (cache de render/frames).

## Regras operacionais

1. **Portão financeiro obrigatório:** antes de executar qualquer chamada paga de IA/mídia, registre e aprove o orçamento teto (`orcamento_teto_usd`, `aprovado_por`, `hard_stop_ativo` e `spike_ab`) e mantenha `execucoes` atualizadas com `id`, `etapa`, `modelo`, `modo`, `duracao_ou_resolucao`, `custo_estimado_usd`, `custo_real_usd`, `response_id`, `arquivo_bruto`, `arquivo_entrega` e `revisao_visual`.
2. **Documentação de referência:** siga os fluxos, limites e padrões descritos em [`docs/MEDIA_PIPELINE.md`](../docs/MEDIA_PIPELINE.md).
3. **Higiene antes de `gitleaks` e commit:** remova todos os diretórios de cache `.hyperframes/` (inclusive aninhados em `compositions/`) antes de rodar `gitleaks` ou commitar. Nunca grave chaves de API, segredos ou caminhos absolutos locais nos arquivos versionados.
