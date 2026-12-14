# AGENTS.md — Regras de Trabalho no Duora

Guia curto para agentes operando neste repositório.

## Documentação oficial do projeto

- Domínio e glossário oficial: [`CONTEXT.md`](CONTEXT.md)
- Visão geral, execução local, PostgreSQL, TURN e front: [`README.md`](README.md)
- Inventário, licenças e orçamentos dos assets do app: [`assets/manifest.md`](assets/manifest.md)
- Gates obrigatórios de merge, lock pesado e isolamento de testes: [`docs/gates-de-merge.md`](docs/gates-de-merge.md)
- Pipeline de mídia, áudio e vídeo do Duora (fonte normativa): [`docs/MEDIA_PIPELINE.md`](docs/MEDIA_PIPELINE.md)
- Referência técnica global de modelos e ferramentas: `~/.claude/knowledge/media-video-pipeline.md`

---

## Regras obrigatórias do Pipeline de Mídia

Todo detalhamento, comandos, schemas e tabelas estão em [`docs/MEDIA_PIPELINE.md`](docs/MEDIA_PIPELINE.md). As regras abaixo são invioláveis:

1. **Isolamento offline (`media-studio/`):**
   - Toda produção de vídeo promo/social, voz, narração ou experimentos de mídia fica isolada em `media-studio/`.
   - **Nunca** misture chamadas pagas de IA/mídia no runtime Java/React do Duora, nem inclua artefatos de `media-studio/` no bundle Vite, no JAR ou na imagem Docker.
   - Os ativos do app em produção continuam seguindo [`assets/manifest.md`](assets/manifest.md) em `src/main/resources/static/assets/`.

2. **Portão financeiro obrigatório:**
   - **Zero chamadas pagas** (Google AI Studio, ElevenLabs, etc.) sem aprovação explícita do dono e teto de orçamento definido.
   - Antes de gerar lotes, registre o planejamento e o teto no manifesto JSON em `media-studio/manifests/` e execute **spike A/B** (2 amostras/falas/variações) para validar qualidade e custo.
   - Aplique **hard-stop** imediato ao atingir o teto aprovado.

3. **Backend padrão (AI Studio vs Vertex AI):**
   - Padrão: **Google AI Studio (Paid Tier, `v1beta`)** via CLI `gemini-api` (`0.7.0+`) com credencial protegida no keyring do SO (validar antes com `gemini-api whoami`; atenção à precedência de `GEMINI_API_KEY`).
   - Limite inline (`-i`) de **20 MB**; acima disso (ou requisição > 100 MB), use `gemini-api files upload <caminho> --wait` (TTL 48h, até 2 GB).
   - **Vertex AI** (`vertexai=True` + `gcs_uri`) apenas quando houver requisito enterprise explícito (VPC-SC, SLA contratual, CMEK, residência regional).

4. **Imagens — Nano Banana 3 (`gemini-nano-banana-3`):**
   - Padrão `2K`, `--thinking-level high`, `--output-mime-type image/png`.
   - **Proibido** passar `--thinking-level low` (erro 400) ou `max_output_tokens` (não suportado).
   - Até **14 referências (`-i`)** por chamada; use **Batch API** (50% de desconto) em lotes aprovados.
   - `9:16` sempre por **recomposição dedicada** passando o master `16:9` como referência — **nunca recorte (`crop`)** `16:9` para `9:16`.
   - Entrega SDR web/promo: `cwebp -q 84 -m 6 -sharp_yuv -metadata none` (`<= 200 KB` / `204.800 B`), sem EXIF/XMP/ICC.
   - **Inspeção visual obrigatória** de toda imagem antes de usá-la em vídeo.

5. **Vídeo — Gemini Omni 1.2 Flash (`gemini-omni-1.2-flash`):**
   - Paid Tier only (sem Batch API). Padrão `1080p`, `delivery: "uri"` + `store=true`, `duration` como string (`"5s"`..`"15s"`) em `response_format`.
   - Prefira **clipes modulares de 4–6 s** montados no HyperFrames em vez de estender um único vídeo até 30 s.
   - Referências: até **6 `--image`** (geração nova, edição e extensão por prompt); até **3 `--video-reference`** (~`3 s`) em clipes `3–10 s` ou no máx. **1** em `11–15 s` (**apenas em geração nova**).
   - Em extensões via `--previous-interaction-id`, **omita `generation_config.video_config.task`** para manter suporte a `--image`.
   - Use **natural-language binding** pela ordem de entrada; **proibidas** tags legadas (`<FIRST_FRAME>`, `<IMAGE_REF_N>`, `<VIDEO_REF_N>`).
   - Áudio: **Braço B padrão** (cena silenciosa `"No dialogue. Soft ambient sound only."` + `--strip-audio` quando aplicável + voz dedicada + ducking) e **Braço A seletivo** (`3–6 s` direto para câmera).
   - **Normalização obrigatória** dos MP4s crus do Omni via FFmpeg `setparams` para `bt709` (corrige tags mistas `smpte170m`/`iec61966-2-1`/`bt709`).

6. **Voz, TTS, SFX e Música:**
   - **ElevenLabs:** `eleven_v4` para falas (atenção: tags inline como `[warmly]` ou `[softly]` consomem créditos), `eleven_ttv_v3` para Voice Design (**nunca** clonar pessoas reais), `eleven_text_to_sound_v2` para SFX; **testar 2 falas antes de lote**.
   - **Gemini 3.8 Flash TTS (`gemini-3.8-flash-tts`):** saída padrão WAV `24 kHz` mono, elegível a Batch API (50% de desconto).
   - **Lyria 3.5 (`lyria-3.5`):** salvar **direto em `.mp3`** (`44.1 kHz` estéreo; nunca passar `.wav` para `--out`), aplicar **ducking `0.14`** sob narração/voz.

7. **Motion & Masterização (HyperFrames + FFmpeg):**
   - Sempre fixar a CLI: `npx --yes hyperframes@0.10.43` (`doctor --json`, `browser ensure`, `check --json --strict`, `snapshot --review`, `render --quality delivery`).
   - Contrato determinístico estrito: elementos `.clip` com `data-start`/`data-duration`, `window.__timelines["<id>"] = tl`, `gsap.fromTo` (nunca `from`), **zero** `Date.now()`, `Math.random()` sem semente, `setTimeout`, `fetch()`, `repeat: -1` ou `transition: all`; `<video>` com `data-has-audio="true"` ou `muted`; `<audio>` com `id` único; `@font-face` local apontando para `.woff2` do projeto.
   - Respeitar **safe zones** `16:9` e `9:16` e transcrever PT-BR com `--model small --language pt` (nunca `small.en`).
   - Masterizar vídeo em **Rec.709** (`yuv420p`) + `loudnorm` e validar sempre no **Google Chrome** + `ffprobe` + `snapshot --review` (**nunca** aprovar cor pelo QuickTime).

8. **Higiene de máquina e segurança:**
   - Em Mac de 16 GB RAM, rode **apenas 1 processo pesado por vez** (e respeite `.claude/locks/duora-pesado.lock` se houver builds/E2E na raiz).
   - **Apague `.hyperframes/`** após `check`/`render` e antes de rodar `gitleaks` ou commitar (evita falso positivo `generic-api-key` de hashes hex em `.hyperframes/cache/check.json`).
   - **Nunca** commite chaves, `.env`, caminhos pessoais absolutos (como prefixos de diretório home) ou assets pesados fora do escopo.
