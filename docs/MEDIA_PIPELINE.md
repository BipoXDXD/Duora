# Pipeline de Mídia, Áudio e Vídeo do Duora

Guia normativo e técnico para produção offline de imagens, vídeos, voz, efeitos sonoros, música e peças em motion design do **Duora**. Complementa [`AGENTS.md`](../AGENTS.md), [`assets/manifest.md`](../assets/manifest.md) e [`CONTEXT.md`](../CONTEXT.md).

---

## 0. Identidade do Duora, Paleta, Tipografia, Acessibilidade e Tetos

### 0.1 Identidade narrativa e cenários do Duora
O Duora é uma rede social de encontros em **dioramas táteis**, sem mascote e sem avatares humanos. Os protagonistas visuais e sonoros de qualquer peça de produto ou divulgação são os **cenários**, os dois **momentos** (`crepusculo` na montagem e `noite` na revelação) e as **peças** pertencentes aos dois **assentos** (`A` e `B`), conforme os espelhos oficiais em `src/main/resources/static/assets/cenarios/`:

| Cenário | ID (`cenario.json`) | Assento A | Assento B | Abertura | Identidade sonora (`assets/manifest.md`) |
|---|---|---|---|---|---|
| **O Terraço Estrelado** | `terraco` | **Telescópio** (obrigatória, centro), Manta, Rádio | **Banco** (obrigatória, centro), Lanterna, Garrafa térmica | Acender a lanterna a dois (`acender-junto`) | Piano contemplativo + brisa noturna (`ambiente.mp3`), `meteoro.mp3`, `revelacao.mp3`, `radio-notas.mp3` (`2,85 s`) |
| **O Pôr do Sol Vermelho** | `praia` | **Cadeira de praia** (obrigatória, centro), Guarda-sol, Violão | **Fogueira** (obrigatória, centro), Cesta de piquenique, Tocha de bambu | Acender a tocha a dois (`acender-junto`) | Violão nylon intimista + ondas costeiras (`ambiente.mp3`), `onda.mp3`, `revelacao.mp3`, `violao-notas.mp3` (`2,56 s`) |

Regras visuais herdadas da direção do projeto (`duora-java-mvp.md`, seção 4):
- Diorama em perspectiva fixa, materiais táteis (madeira, cerâmica, tecido, pedra, metal quente) e iluminação acolhedora dos objetos contra o céu profundo.
- Sem avatares humanos no app nem mascotes artificiais inventados em campanhas; pessoas reais ou mãos/silhuetas só entram em peças promocionais aprovadas pelo dono quando fizer sentido narrativo.
- Nunca integrar assets com perspectiva ou iluminação incompatíveis, aparência de clipart, halos em recortes, texto ilegível ou contraste insuficiente.

### 0.2 Paleta oficial (`frontend/src/estilos/tokens.css`)
Toda peça visual, composição HyperFrames, legenda ou thumbnail deve usar exatamente os tokens oficiais do Duora:

| Token CSS | Hex | Papel no Duora e no Motion |
|---|---:|---|
| `--noite-950` | `#08131f` | Fundo profundo, barras e contraste máximo |
| `--noite-900` | `#0d1f30` | Base noturna e superfícies principais |
| `--noite-800` | `#132b40` | Fundo e estrutura do app |
| `--noite-700` | `#1b3a55` | Superfícies elevadas e bordas |
| `--ceu-600` | `#345e78` | Profundidade e regiões do cenário |
| `--ceu-400` | `#6f93ab` | Camada intermediária fria / céu |
| `--marfim` | `#f5f1e7` | Texto principal e superfícies claras |
| `--texto-2` | `#c9d4dd` | Texto secundário |
| `--texto-3` | `#9db1c2` | Metadados e legendas discretas |
| `--ambar` | `#f2bd70` | Luz quente (lanterna/fogueira) e ação principal |
| `--ambar-claro` | `#f7d39e` | Realce de brilho e estado hover/foco |
| `--ambar-tinta` | `#2b1a04` | Texto escuro sobre botões/selos `--ambar` |
| `--verde-agua` | `#a8d5c5` | Confirmação, prontidão e participação |
| `--coral` | `#f09a91` | Erro/alerta (sempre com texto/ícone) e calor de pôr do sol |

Em animações e gradientes no HyperFrames, declare interpolação perceptual em **`oklch`**:
```css
@property --ceu-grad-inicio {
  syntax: "<color>";
  inherits: false;
  initial-value: #08131f;
}

.fundo-terraco {
  background: linear-gradient(180deg in oklch, var(--ceu-grad-inicio) 0%, var(--noite-800) 60%, var(--ceu-600) 100%);
}
```
Sobre fundos escuros (`--noite-950` / `--noite-900`), prefira acentos com **luminância alta e croma moderado** (`--marfim`, `--ambar-claro`, `--verde-agua`) em vez de saturação estourada. Ao espelhar controles ou cartões da UI real no HyperFrames, preserve os tokens estruturais de `frontend/src/estilos/tokens.css`: `--raio: 10px`, escala espacial `--e-1`..`--e-8` (`4px`, `8px`, `12px`, `16px`, `24px`, `32px`, `48px`, `64px`), anel `--foco: 0 0 0 3px var(--noite-900), 0 0 0 6px var(--ambar)` e `--transicao: 180ms ease-out`.

### 0.3 Tipografia oficial
As fontes oficiais são servidas localmente e têm licença `SIL OFL 1.1` em `src/main/resources/static/assets/fonts/`:
- **Corpo e UI:** `Atkinson Hyperlegible Next` — pesos `400` e `600` (`atkinson-next-400.woff2`, `atkinson-next-600.woff2`).
- **Títulos:** `Fraunces` — peso `600` (`fraunces-600.woff2`).

Em composições HyperFrames, copie os `.woff2` necessários para `media-studio/compositions/<projeto>/assets/fonts/` e declare `@font-face` explícito (sem CDN externo).

### 0.4 Acessibilidade e som no Duora
- **`prefers-reduced-motion`:** toda animação no app respeita redução de movimento com equivalente estático (ex.: meteoros/revelação); no motion promocional, evite flicker, strobe e câmera frenética.
- **Som desligado por padrão:** no app, tudo funciona em silêncio e áudio só toca após escolha explícita da pessoa.
- **Narração dispensável:** se houver narração em fluxos ou vídeos de produto, ela deve ser curta, acompanhada de transcrição/legendas legíveis e opção de pular.
- **Teto de SFX (WCAG 1.4.2):** eventos sonoros automáticos ou de interação em cenário devem durar **`<= 2,9 s`** (ex.: `radio-notas.mp3` = `2,85 s`; `violao-notas.mp3` = `2,56 s`).

### 0.5 Tetos de arquivo e orçamento técnico do Duora

| Artefato | Teto obrigatório no Duora | Referência / Verificação |
|---|---|---|
| **JS inicial do front (gzip nível 9)** | **`<= 102.400 B` (`100 KB`; meta `80 KB`)** | `TamanhoDoJsInicialTest` (`./mvnw verify`) |
| **Chunks do front (sem gzip)** | **`<= 512.000 B` (`500 KB`)**; motor 3D **`<= 768.000 B`** | `ChunksDoFrontTest` (`./mvnw verify`) |
| **Isolamento de build** | **`0 B` de `media-studio/` no Vite, JAR ou Docker** | Escopo fora de `frontend/` e `src/` |
| **Imagens promo/web SDR (`.webp`)** | **`<= 204.800 B` (`200 KB`)**, zero `EXIF`/`XMP`/`ICC` | `cwebp -q 84 -m 6 -sharp_yuv -metadata none` |
| **Miniaturas 3D do app** | `256×256` WebP q92, **`<= 25 KB`** | [`assets/manifest.md`](../assets/manifest.md) |
| **Posters de cenário do app** | `1920×1080` WebP q90, **`<= 665.600 B` (`650 KiB`)** | [`assets/manifest.md`](../assets/manifest.md) |
| **Texturas / Céus / `.glb` 3D** | Texturas 2K WebP q92, céus `2560×1440` WebP q92, `.glb` com `KHR_mesh_quantization` + `EXT_texture_webp` (**zero Draco/Meshopt WASM**) | [`assets/manifest.md`](../assets/manifest.md) |
| **Áudio estático in-app (fala / SFX UI)** | MP3 **mono**, `44.1 kHz`, CBR `64 kbps`, `-18 LUFS` (voz) / `-20 LUFS` (SFX UI), `<= -1.5 dBTP`, zero tags/Xing; **`<= 64 KB` fala / `<= 20 KB` SFX UI** | FFmpeg (`-map_metadata -1 -id3v2_version 0 -write_xing 0`) |
| **Áudio de cenário 3D (ambiente / evento)** | MP3 `48 kHz`, `192 kbps`, `-20 LUFS`, eventos `<= 2,9 s` (WCAG 1.4.2) | [`assets/manifest.md`](../assets/manifest.md) |
| **Master de vídeo social/promo (`.mp4`)** | `1920×1080` ou `1080×1920`, `30 fps`, Rec.709 `yuv420p`, `-16` a `-14 LUFS`, `<= -1.0 dBTP`, AAC `192 kbps` `48 kHz` estéreo | `ffprobe` + `ffmpeg` + Google Chrome |

---

## 1. Arquitetura, Isolamento (`media-studio/`) e Portão Financeiro

### 1.1 Isolamento offline em `media-studio/`
Todo trabalho de geração de mídia paga, montagem HyperFrames, narração, trilha e masterização de vídeo ocorre **offline** dentro de `media-studio/`, completamente desacoplado do runtime Spring Boot / React:

```text
media-studio/
  README.md
  scripts/                        # Automação versionável (ffmpeg, render, validação)
  manifests/
    manifesto-exemplo.json        # Registro de orçamento, teto, custos e execuções aprovadas
  prompts/                        # Prompts versionáveis por cena/campanha
  raw/                            # Saídas brutas da API (ignorado pelo Git)
  compositions/                   # Projetos HyperFrames (index.html, compositions/*.html, assets/fonts/)
  renders/                        # Intermediários renderizados e normalizados Rec.709 (ignorado pelo Git)
  out/                            # Entregáveis finais validados (MP4 / WebP SDR; ignorado pelo Git)
```

Regras de isolamento:
1. **Zero dependências pagas no app:** o backend Java e o frontend React nunca importam SDKs de geração de imagem/vídeo/TTS nem servem arquivos de `media-studio/`.
2. **Nada entra no bundle por acidente:** `frontend/` nunca referencia `media-studio/`; o `pom.xml` e o `Dockerfile` nunca empacotam `media-studio/` no JAR ou na imagem de produção.
3. **Promoção explícita:** se uma imagem SDR ou áudio estático gerado em `media-studio/` for promovido para uso no produto, ele deve ser otimizado segundo a tabela da Seção 0.5, movido para `src/main/resources/static/assets/...` e registrado em [`assets/manifest.md`](../assets/manifest.md).

### 1.2 Portão financeiro obrigatório e hard-stop
1. **Aprovação prévia explícita:** nenhuma chamada paga (`gemini-nano-banana-3`, `gemini-omni-1.2-flash`, `gemini-3.8-flash-tts`, `lyria-3.5`, ElevenLabs) pode ser executada sem autorização explícita do dono e teto em USD definido para a tarefa.
2. **Dry-run / validação de schema antes do gasto:** valide argumentos e payloads localmente (`gemini-api video --schema`, `--dry-run`, conferência de tokens/caracteres) antes de disparar o primeiro job pago.
3. **Spike A/B antes de lotes:** gere no máximo **2 variações** (2 imagens-guia, 2 falas de audition ou 1 clipe curto de `5 s`) para aprovação visual/auditiva e conferência de custo real antes de produzir uma sequência inteira.
4. **Hard-stop no manifesto:** cada geração paga é anotada em `media-studio/manifests/<campanha>.json`. Ao atingir ou projetar ultrapassar `orcamento_teto_usd`, **pare imediatamente** e solicite nova autorização antes de continuar.

### 1.3 Exemplo de manifesto (`media-studio/manifests/manifesto-exemplo.json`)
```json
{
  "campanha": "lancamento-terraco-teaser",
  "cenario": "terraco",
  "aprovado_por": "pendente_aprovacao_dono",
  "orcamento_teto_usd": 5.00,
  "gasto_acumulado_usd": 0.00,
  "hard_stop_ativo": true,
  "spike_ab": {
    "amostras_planejadas": 2,
    "custo_estimado_usd": 0.15,
    "aprovado": false
  },
  "execucoes": [
    {
      "id": "keyframe-terraco-16x9",
      "etapa": "imagem",
      "modelo": "gemini-nano-banana-3",
      "modo": "standard",
      "duracao_ou_resolucao": "2K (16:9)",
      "status": "planejado",
      "custo_estimado_usd": 0.0504,
      "custo_real_usd": 0.0,
      "response_id": "exemplo-nao-executado",
      "arquivo_bruto": "media-studio/raw/keyframe-terraco-16x9.png",
      "arquivo_entrega": "media-studio/out/keyframe-terraco-16x9.webp",
      "revisao_visual": "pendente"
    }
  ]
}
```

---

## 2. Backend Padrão (Google AI Studio vs Vertex AI)

O SDK oficial (`google-genai >= 3.8.0` em Python e `@google/genai >= 3.8.0` em JS/TS) é unificado entre os dois provedores, mas o backend padrão do Duora é o **Google AI Studio (Paid Tier, `v1beta`)** via CLI `gemini-api` (`0.7.0+`).

| Dimensão | Google AI Studio (Padrão do Duora) | Vertex AI (Apenas requisito enterprise) |
|---|---|---|
| **Endpoint padrão** | `https://generativelanguage.googleapis.com` (`v1` estável; `v1beta` opt-in) | `https://{region}-aiplatform.googleapis.com` |
| **Autenticação** | OS keyring via `gemini-api configure` (preferido), `GEMINI_API_KEY` ou `config.yaml` (`--no-keyring`) | GCP IAM, Service Accounts, OAuth2 de curta duração, Workload Identity Federation |
| **Faturamento & Cotas** | Free Tier **não** cobre Nano Banana 3 nem Omni 1.2 Flash; usar **Paid Tier** pré-pago/pay-as-you-go com teto mensal | Cloud Billing GCP + Provisioned Throughput |
| **Versão da API (`v1` vs `v1beta`)** | SDK `>= 3.0.0` usa `v1` por padrão; recursos `v1beta` incluem transparência RGBA/máscaras/`8K`/`upscale`/`svg_layering` no Nano Banana 3 e `POST /v1beta/voices`. A CLI `gemini-api` usa `v1beta` por padrão (`--api-version`). | Endpoints regionais Vertex AI; exige `gcs_uri` (`gs://...`) quando `delivery="uri"` |
| **Interactions API** | `store=True` padrão (55 dias no Paid Tier, 1 dia no Free Tier); `previous_interaction_id` para encadeamento | Suportada no ecossistema GCP com estado em buckets do projeto |
| **Files API** | `gemini-api files upload <caminho> --wait`, **TTL de 48h**, até **2 GB** por arquivo (PDF até 50 MB); URIs `files/<id>` funcionam entre `v1` e `v1beta` | Buckets Google Cloud Storage (`gs://...`) |
| **Batch API** | **50% de desconto** (`gemini-nano-banana-3`, `gemini-3.8-flash-tts`). **Não suportado** por `gemini-omni-1.2-flash` nem `gemini-decision-1` | Batch Prediction Jobs integrados a GCS/BigQuery |
| **Compliance / Rede** | Endpoints públicos; **Paid Tier** não usa conteúdo para treinar modelos | **VPC-SC**, PSC, allowlist de IP, **CMEK**, residência regional, HIPAA/SOC 2, SLA contratual |

### Regras operacionais de autenticação e upload
- **Credencial no keyring e armadilha de ambiente:** `GEMINI_API_KEY` exportada no shell tem precedência sobre o keyring do sistema operacional e sobre `config.yaml`, podendo faturar o projeto errado. Valide **sempre** antes de qualquer chamada:
  ```bash
  gemini-api whoami
  # Ou, para garantir uso exclusivo do keyring ignorando variável de ambiente:
  env -u GEMINI_API_KEY gemini-api whoami
  ```
- **Limite de anexo inline (`-i`):** arquivos inline passam de forma direta apenas até **`20 MB`** (e a requisição total não deve ultrapassar `100 MB`). Acima de `20 MB`, envie antes pela Files API (TTL 48h, até 2 GB):
  ```bash
  gemini-api files upload media-studio/raw/referencia.mp4 --wait
  ```
- **Migração para Vertex AI:** use `vertexai=True` e buckets GCS (`gs://...`) **somente** se houver exigência contratual/enterprise (VPC-SC, CMEK, SLA ou residência regional de dados).

---

## 3. Geração de Imagem — Nano Banana 3 (`gemini-nano-banana-3`)

Modelo padrão para keyframes dos dioramas do Duora, cartões sociais, camadas para parallax e recomposição vertical. **Elegível apenas no Paid Tier.**

- **Limites de tokens:** `131.072` input / `65.536` output. **Nunca passe `max_output_tokens`** (parâmetro não suportado).
- **Preços (Google AI Studio):** Input `$1.50 / 1M` tokens (Standard) · `$0.75 / 1M` (Batch); Text/Thinking output `$7.50 / 1M` (Standard) · `$3.75 / 1M` (Batch); Imagens `$30.00 / 1M` output tokens (Standard) · `$15.00 / 1M` (Batch).

| Resolução | Output tokens | Standard / img | Batch / img (50% desc.) | Uso no Duora |
|---|---:|---:|---:|---|
| `1K` | `1.120` | `$0.0336` | `$0.0168` | Rascunhos iniciais de composição |
| **`2K`** | **`1.680`** | **`$0.0504`** | **`$0.0252`** | **Padrão de produção SDR (web, posters, keyframes para vídeo)** |
| `4K` | `3.780` | `$0.1130` | `$0.0567` | Print ou zoom pesado (timeout `>= 300s`) |
| `8K` | `11.340` | `$0.3402` | `$0.1701` | Requer `v1beta`; timeout `>= 300s` |

### Parâmetros obrigatórios e recursos `v1beta`
1. **Pensamento (`--thinking-level`):** use **`high`** por padrão para cenas multi-referência, iluminação coerente e decomposição. Aceita `minimal`, `medium` ou `high`. **Nunca passe `low`** (retorna `400 INVALID_ARGUMENT`).
2. **Formato explícito:** passe sempre `--output-mime-type image/png`. Sem ele, `background="auto"` alterna entre `.jpg` (opaco) e `.png` (transparente).
3. **Referências múltiplas:** até **14 imagens de referência** por chamada (`-i` repetível, respeitando limite inline de `20 MB` ou Files API).
4. **Proporções e regra de `9:16`:** suporta `1:1`, `2:3`, `3:2`, `3:4`, `4:3`, `4:5`, `5:4`, `9:16`, `16:9`, `21:9`, `1:8`, `8:1`, `1:4`, `4:1`. **Regra inviolável:** para gerar versão vertical `9:16`, faça **recomposição dedicada** passando o master `16:9` como referência (`-i master_16x9.png`) e ajustando enquadramento para a safe zone vertical — **nunca recorte (`crop`)** uma cena `16:9` para `9:16`.
5. **Transparência RGBA (`--background transparent`):** gera PNG RGBA nativo (incompatível com `image/jpeg` → erro `400`). Para recortes limpos sem halo em objetos do diorama, aplique threshold em pixels esparsos `alpha < 16`.
6. **Decomposição em camadas:** para animar fundo, mureta/areia e peças em parallax no HyperFrames, peça split em 3 a 6 camadas PNG em tela cheia mantendo `background="auto"`, `image/png`, mesmo `aspect_ratio`, `thinking_level="high"` e instrução explícita para não recortar nem recentralizar.
7. **Upscale (`--task upscale`):** `generation_config.image_config.task="upscale"` aceita apenas imagens na entrada (sem prompt de texto e omitindo `aspect_ratio`; `8K` exige entrada `>= 2K`).
8. **Vetorização em camadas (`--task svg_layering`):** somente single-turn (sem `previous_interaction_id`, sem tools, `thinking_level` `medium` ou `high`); devolve `image/svg+xml` editável (`<text>`, `<g>`) + preview PNG.
9. **Edição por máscara dura (`--mask` / `ImageMetadata`):** passe a base com `reference_type="base_image"` e a máscara PNG lossless nas mesmas dimensões com `reference_type="mask"` (branco `> 127` edita; preto preserva).
10. **Batch API:** sempre que gerar variações aprovadas em lote (ex.: conjuntos de keyframes ou card sets), prefira Batch para obter **50% de desconto**.
11. **Acabamento SDR e inspeção obrigatória:**
    - Calibre sempre em **SDR (macOS IPS SDR ~500 nits, sRGB / Rec.709)**; evite HDR na geração/entrega padrão.
    - Para entrega web/promo em `.webp`, redimensione apenas se necessário via Lanczos e converta com:
      ```bash
      cwebp -q 84 -m 6 -sharp_yuv -metadata none media-studio/raw/cena.png -o media-studio/out/cena.webp
      ```
      Confira que o arquivo final tem **`<= 204.800 B` (`200 KB`)** e zero metadados `EXIF`/`XMP`/`ICC`.
    - **Inspeção visual obrigatória:** abra e inspecione toda imagem gerada (perspectiva, proporção das peças, iluminação âmbar/noite, ausência de artefatos) antes de enviá-la ao Omni 1.2 Flash.

---

## 4. Geração de Vídeo — Gemini Omni 1.2 Flash (`gemini-omni-1.2-flash`)

Modelo multimodal para planos animados dos cenários do Duora com áudio sincronizado opcional. **Paid Tier only** — **não suporta Batch API**, Flex/Priority nem Provisioned Throughput.

### 4.1 Preços e especificações por resolução
Output de vídeo: `$12.00 / 1M` tokens · Texto: `$9.00 / 1M` · Input: `$1.50 / 1M`.

| Resolução | Dimensões (`16:9` / `9:16`) | Tokens / s | Custo / s | Clipe 5 s | Clipe 10 s | Clipe 15 s |
|---|---|---:|---:|---:|---:|---:|
| `360p` | `640×360` / `360×640` | `1.931` | `$0.023/s` | `~$0.115` | `~$0.23` | `~$0.345` |
| `720p` (padrão) | `1280×720` / `720×1280` | `5.792` | `$0.070/s` | `~$0.35` | `~$0.70` | `~$1.04` |
| **`1080p`** (upsampled) | **`1920×1080` / `1080×1920`** | **`8.688`** | **`$0.104/s`** | **`~$0.52`** | **`~$1.04`** | **`~$1.56`** |
| `4k` (upsampled) | `3840×2160` / `2160×3840` | `17.376` | `$0.209/s` | `~$1.045` | `~$2.09` | `~$3.135` |

> **Entrega obrigatória para `1080p` (`> 4 MB`):** configure `delivery: "uri"` em `response_format` e `store=true` na Interactions API (em Vertex AI, exige `gcs_uri`).

### 4.2 Durações, modularidade e extensão
- **Geração nova** (T2V, I2V first-frame, R2V) e **edição**: **`3s` a `15s`** por chamada (`response_format.duration` como string `"3s"`..`"15s"`).
- **Interpolação entre dois quadros** (`first_frame` + `last_frame`): **`3s` a `10s`** (acima de `10s` retorna `INVALID_ARGUMENT`). Usar o mesmo quadro em ambas as pontas gera loop contínuo (útil para brisa de lanternas ou ondas sutis).
- **Extensão de vídeo:** **`3s` a `10s` por turno**, usando os últimos `10s` como contexto, até **`30s` acumulados** (apenas *append* ao final).
- **Por que preferir clipes modulares de `4–6 s` no HyperFrames em vez de estender até `30 s`:**
  1. **Custo isolado de *reroll*:** errar um detalhe aos 22 s de uma extensão desperdiça toda a cadeia; um clipe de `4–6 s` em `1080p` custa `~$0.42–$0.62` e isola correções.
  2. **Sincronia e produto real:** no HyperFrames cada plano entra no frame exato da batida/narração (`30 fps`), alternando com UI real do Duora, legendas seguras e zero *drift* de cor ou timbre.
- **Regra crítica em extensões (`--previous-interaction-id`):** **omita `generation_config.video_config.task`** ao estender por prompt natural; definir `task="extend"` ativa um gateway rígido de vídeo único que bloqueia imagens de referência (`--image`). Só use `task` como fallback se a extensão por prompt falhar.

### 4.3 Referências, binding em linguagem natural e schema da CLI
- **Imagens de referência (`--image`):** até **6 imagens** em geração nova (R2V), edição e extensão por prompt (inclusive em `15s`).
- **Vídeos de referência (`--video-reference`):** duração ideal **`~3s`** (recorte antes com FFmpeg sem keyframe drop). Limite de **até 3 vídeos** para clipes de `3s–10s` e **no máximo 1 vídeo** para `11s–15s`. **Permitido apenas em geração nova** (proibido em edição ou extensão; o áudio do vídeo de referência é ignorado).
- **Natural-language binding (obrigatório):** ligue as mídias pela ordem em `input` usando texto natural claro (ex.: `"The rooftop terrace from the first image sits under a deep navy sky while the warm amber lantern from the second image glows gently on the stone floor..."`).
- **Tags legadas proibidas:** nunca escreva `<FIRST_FRAME>`, `<LAST_FRAME>`, `<IMAGE_REF_N>`, `<VIDEO_REF_N>` ou `[# Sources ...]`.
- **Negativos e plano único:** `system_instruction`, `temperature`, `top_p`, `stop_sequences` e `negative_prompt` **não são suportados**. Escreva todas as restrições diretamente no prompt (ex.: `"In a single continuous shot, no scene cuts, no dialogue, no text overlays, no human faces"`).
- **Schema da CLI (`gemini-api video`, `0.7.0+`):** `duration` é passada como string `google-duration` dentro de `response_format` via `--body`. Sempre verifique com `gemini-api video --schema` e `--dry-run` antes de rodar chamadas pagas:
  ```bash
  gemini-api video --schema
  ```
  Exemplo de payload `--body`:
  ```json
  {
    "response_format": {
      "type": "video",
      "duration": "5s",
      "delivery": "uri"
    }
  }
  ```

### 4.4 Estratégia híbrida de áudio (Braço B padrão vs Braço A seletivo)
- **Braço B (padrão no Duora — modular dublado):** gere o vídeo sem falas (`"No dialogue. Soft ambient sound only."`) ou remova a trilha ao editar (`--strip-audio`, pois manter a trilha existente faz o Omni tentar preservá-la/alterá-la em vez de regenerar). Aplique narração em PT-BR (ElevenLabs / Gemini 3.8 Flash TTS) e música/SFX mixados no HyperFrames + FFmpeg.
- **Braço A (seletivo — áudio/fala nativa):** reservado apenas para planos curtos de **`3–6 s`** com fala direta ou SFX orgânico gerado junto da cena, ciente de que PT-BR nativo pode variar em sotaque/pronúncia e exige revisão auditiva rigorosa.

### 4.5 Restrições regionais, SynthID e correção de cor obrigatória dos MP4s crus
- **Restrições regionais e segurança:** upload de vídeos para edição, extensão ou `--video-reference` é bloqueado no EEE (EEA), Suíça, Reino Unido e alguns estados dos EUA (sintoma: job termina rápido com `total_output_tokens: 0` ou sem vídeo). Extensão via `--previous-interaction-id` de vídeos gerados pelo próprio modelo funciona globalmente. Não é possível estender vídeo enviado de pessoa já falando para inserir novo diálogo. Todo vídeo traz marca d'água invisível **SynthID**.
- **Correção de cor obrigatória (MP4 cru do Omni):** clipes crus baixados do Omni frequentemente saem com metadados de cor mistos ou inconsistentes (`smpte170m`, `iec61966-2-1` e `bt709`). Antes de importar o clipe no HyperFrames ou compor o master, **normalize obrigatoriamente** as tags e o stream para **Rec.709 (`bt709`, `tv` range, `yuv420p`)** via FFmpeg `setparams`:
  ```bash
  ffmpeg -nostdin -y -i media-studio/raw/omni_clip.mp4 \
    -vf "setparams=color_primaries=bt709:color_trc=bt709:colorspace=bt709:range=tv" \
    -c:v libx264 -preset slow -crf 18 -pix_fmt yuv420p \
    -colorspace bt709 -color_primaries bt709 -color_trc bt709 -color_range tv \
    -c:a aac -b:a 192k -ar 48000 \
    media-studio/renders/omni_clip_bt709.mp4
  ```

---

## 5. Voz, TTS, SFX e Música

### 5.1 ElevenLabs (prioridade para voz autoral e SFX)
- **`eleven_v4` (falas finais):** excelente naturalidade em PT-BR e EN-US. Aceita tags direcionais inline como `[warmly]` ou `[softly]` — **atenção: os caracteres das tags entram na cobrança de créditos**; use apenas onde mudarem a interpretação.
- **`eleven_ttv_v3` (Voice Design):** crie vozes originais por descrição textual (tom calmo, acolhedor, noturno para combinar com o Duora). **Nunca clone vozes de pessoas reais.**
- **`eleven_text_to_sound_v2` (SFX):** efeitos curtos e táteis (fósforo/lanterna acendendo, páginas/peças encaixando, brisa, ondas, brilho de revelação).
- **Audition obrigatório:** antes de gerar um lote de falas, teste **2 falas representativas**, ouça diretamente, valide pronúncia PT-BR, duração e transcrição.

### 5.2 Gemini 3.8 Flash TTS (`gemini-3.8-flash-tts`)
Alternativa econômica e compatível com Batch API (**50% de desconto**):
- **Preços:**
  - Promocional (até `31/12/2026`): `$0.50 / 1M` tokens input texto + `$9.00 / 1M` tokens output áudio (`~$0.00225` por `10 s` Standard; `~$0.001125` Batch/Flex).
  - A partir de `01/01/2027`: `$1.00 / 1M` input + `$18.00 / 1M` output (`~$0.0045` por `10 s` Standard).
- **Formato de saída:** chamada unária retorna **WAV `24 kHz` mono** (`audio/wav`, cabeçalho RIFF 44 bytes; streaming usa `audio/l16`).
- **Voice Design nativo (`POST /v1beta/voices` ou `--voice-prompt`):** cria `voice_...` persistente (`store=True`, máx. 200 vozes/projeto, TTL 1 ano) ou `voicekey_...` (`store=False`, TTL 7 dias). Suporta `speech_metadata`, tags vocais inline e `--language pt-BR`.

### 5.3 Música — Lyria 3.5 (`lyria-3.5`)
- **Preços (Paid Tier only):**
  - `lyria-3.5` (faixa estruturada completa): **`$0.08` por faixa**.
  - `lyria-3-clip-preview` (`30 s`): **`$0.04` por clipe**.
  - *Nota de depreciação:* `lyria-realtime-exp` e Live Music API estão depreciados (desligamento em `15/12/2026`).
- **Regra crítica de formato de saída:** a saída nativa do Lyria 3.5 é **MP3 estéreo `44.1 kHz`** — salve **direto em `.mp3`** e **nunca passe `.wav` para `--out`**.
- **Prompt e ducking:** especifique sempre BPM, instrumentação coerente com o cenário (`terraco`: piano contemplativo / Rhodes lo-fi; `praia`: violão nylon intimista + pad quente) e `"instrumental only, no vocals"` quando servir de cama sob narração. Como as faixas saem quentes (~`-11.8 LUFS`), aplique **ducking de `0.14`** (`~ -17 dB`) sob voz na composição.

### 5.4 Tabela comparativa de mixagem (Vídeo MP4 vs In-App Estático vs Cenário 3D)

| Parâmetro | Vídeo Social / Promo (`.mp4`) | Áudio Estático In-App (fala / SFX UI `.mp3`) | Áudio de Cenário 3D (`assets/manifest.md`) |
|---|---|---|---|
| **Loudness integrado** | **`-16` a `-14 LUFS`** | **`-18 LUFS`** (voz) / **`-20 LUFS`** (SFX UI) | **`-20 LUFS`** (loops e eventos 3D) |
| **True Peak máximo** | **`<= -1.0 dBTP`** | **`<= -1.5 dBTP`** | **`<= -1.5 dBTP`** |
| **Música sob voz (*ducking*)** | **`0.14` de ganho** (`~ -17 dB`) | Sem cama contínua sob falas | Sem fala; ambiente `-10` a `-12 dB` na mix |
| **Codec e taxa** | AAC `192 kbps`, `48 kHz` estéreo | MP3 **mono**, `44.1 kHz`, CBR `64 kbps` | MP3 `192 kbps`, `48 kHz` |
| **Metadados / headers** | `-movflags +faststart` | `-map_metadata -1 -id3v2_version 0 -write_xing 0` | Limpos |
| **Teto / duração / sync** | Pico do SFX **1 frame após** impacto visual (`+3` a `+6 dB` sobre cama); energia `> 150 Hz` para falante mobile | Silêncio aparado nas pontas (`silenceremove`); **`<= 64 KB`** fala / **`<= 20 KB`** SFX UI | Eventos automáticos **`<= 2,9 s`** (WCAG 1.4.2) |

---

## 6. Edição, Motion Design e Masterização (HyperFrames + FFmpeg)

### 6.1 CLI pinada (`hyperframes@0.10.43`)
O manifesto local do plugin pode declarar uma versão interna inexistente no registro npm; em qualquer shell, script ou automação sem TTY, fixe **sempre** a versão publicada `0.10.43`:

```bash
npx --yes hyperframes@0.10.43 doctor --json
npx --yes hyperframes@0.10.43 browser ensure
npx --yes hyperframes@0.10.43 check --json --strict
npx --yes hyperframes@0.10.43 snapshot --review
npx --yes hyperframes@0.10.43 render --quality delivery -o media-studio/renders/raw.mp4
```

### 6.2 Contrato determinístico estrito (HTML / CSS / GSAP)
1. **Elementos temporizados:** todo elemento temporizado usa `class="clip"`, `data-start` e `data-duration` (segundos locais da composição). A duração total do vídeo vem do `data-duration` de `#root`.
2. **Timeline determinística:** cada composição cria uma timeline pausada (`gsap.timeline({ paused: true })`) e registra ao final do script:
   ```js
   window.__timelines["<data-composition-id>"] = tl;
   ```
   O `id` do host deve bater com `data-composition-id` e com a chave em `window.__timelines`. Use **sempre `gsap.fromTo(...)`** — **nunca `gsap.from(...)`** (causa drift ao fazer *seek* quadro a quadro). Nunca aninhe timelines de cenas com `tl.add(...)` nem chame `tl.play()`.
3. **Proibições de determinismo:** zero `Date.now()`, `Math.random()` sem semente determinística, `fetch()`, `setTimeout`, `setInterval`, `requestAnimationFrame` ou `repeat: -1`.
4. **Proibições de GSAP / CSS:**
   - **Nunca** anime `display`, `visibility` ou `autoAlpha` diretamente no elemento `.clip` (anime um filho interno).
   - Camadas internas que alternam visibilidade usam `autoAlpha` (não `visibility` isolado).
   - **Zero `transform` CSS** em elemento animado pelo GSAP.
   - **Proibido `transition: all`.**
5. **Mídia e áudio:** nunca chame `.play()`, `.pause()` ou *seek* manual em `<video>`/`<audio>`. Todo `<video>` com trilha sonora própria exige `data-has-audio="true"`; se mudo, adicione `muted`. Todo `<audio>` exige um `id` único (sem `id`, fica mudo no mix final). Não use `crossorigin` em mídia local.
6. **Sub-composições, fontes e variáveis:** cenas em `compositions/*.html` ficam inteiras dentro de `<template>` com `#root { position: absolute; inset: 0; }`. Copie `atkinson-next-400.woff2`, `atkinson-next-600.woff2` e `fraunces-600.woff2` para `assets/fonts/` do projeto HyperFrames e declare `@font-face` local (usar família externa sem `@font-face` falha `font_family_without_font_face`). Parametrize textos, mídias e tokens com `data-var-text`, `data-var-src` e `var(--token)` em `data-composition-variables`.
7. **Lanes (`data-track-index` / `data-track-kind`):** use `data-track-kind="graphics"` em cenas/overlays e `data-track-kind="captions"` no host único de legendas; clipes sem sobreposição compartilham a mesma lane, e o empilhamento visual segue `z-index`.

### 6.3 Safe Zones (`16:9` e `9:16`) e Transcrição Whisper PT-BR
- **16:9 (`1920×1080`, `30 fps`):** grade de 12 colunas (margem externa `80–120 px`, gutter `24–32 px`, baseline `8 px`). Conteúdo crítico dentro de **90% action-safe**; títulos e legendas dentro de **80% title-safe** (legendas posicionadas a `80–120 px` da base).
- **9:16 (`1080×1920`, `30 fps`):** **recomposto verticalmente** (nunca recortado nem espremido de `16:9`). Toda cópia legível, legenda e peça essencial do diorama deve caber na faixa segura universal (Reels / Shorts / TikTok):
  - **`y = 288..1248 px`**
  - **`x = 120..888 px`**, estreitando para **`x <= 780 px` abaixo de `y = 840 px`** (área dos botões laterais de ação).
  - Tipografia legível **`>= 28 px`**, máximo ~5 palavras por linha de headline.
- **Transcrição PT-BR (`whisper` via HyperFrames):** o padrão da CLI usa `small.en`, que **traduz** português para inglês! Em qualquer áudio em português, force o modelo multilíngue e o idioma:
  ```bash
  npx --yes hyperframes@0.10.43 transcribe media-studio/raw/locucao.wav --model small --language pt --json
  ```
  Pós-processamento das legendas:
  - Remova tokens finais alucinados em silêncio (`silencedetect=noise=-35dB:d=0.6`).
  - Agrupe **4–6 palavras** em ritmo calmo (padrão Duora) ou **2–3 palavras** em trechos curtos.
  - Ajuste fonte automaticamente com `window.__hyperframes.fitTextFontSize(...)` e finalize cada bloco com *hard kill* (`tl.set(grupo, { opacity: 0, visibility: "hidden" }, fim)`).

### 6.4 Direção de Arte em Movimento (*Calm-Sharp* aplicada ao Duora)
O ritmo do Duora é contemplativo, tátil e preciso — eixo **Calm-Sharp**:
- **Curvas e tempos:** entradas com desaceleração longa (`expo.out` ou `power4.out`, `0.35–0.6 s`); movimentos de câmera suaves dos dois lados (`power2.inOut`, `0.8–2.0 s`); saídas **40–50% mais curtas** que entradas (`power3.in`).
- **Zero bounce/overshoot em UI e títulos:** headlines em `Fraunces` e controles em `Atkinson Hyperlegible Next` aterrissam com precisão e permanecem imóveis até sair. Sem respiração/pulsação contínua em cards ou textos.
- **Hierarquia e parallax:** 1 foco principal por plano (regra dos terços `33% / 67%`, hierarquia `tamanho > contraste > cor > posição`). Próximo elemento entra aos `30–50%` do anterior; staggers `60–120 ms` (palavras) e `40–80 ms` (itens); mínimo `>= 0.3 s` de repouso (*hold*) após cada batida; deslocamento máximo de `<= 1/3` do quadro sem keyframe intermediário. Divida a profundidade em 3 camadas (`bg 0.1–0.3x`, `mid 0.5–0.7x`, `fg 1.0–1.5x`) e use **no máximo 1 movimento de câmera por plano**.
- **Beat-sync e cortes:**
  - Calcule pontos musicais cumulativamente a partir do `offset` do beat 1 e arredonde apenas no fim para evitar drift:
    ```js
    const framesPerBeat = (60 / bpm) * fps;
    const frameCorte = Math.round(offsetFrames + i * framesPerBeat * compasso);
    ```
  - Arco narrativo: *Establish* (8–16 beats, diorama inteiro) → *Develop* (8 → 4 beats, interação das peças A/B) → *Climax* (1–2 beats, acender junto / revelação noturna) → *Resolve* (hold `1.5–3 s` no convite/marca Duora).
  - Transições: **hard cut** na ação como padrão; use **J-cut** (áudio B entra `4–12 frames` antes) e **L-cut** (áudio A vaza `12–24 frames` sobre B) ou **match cut** motivado com parcimônia.

### 6.5 Receitas FFmpeg de produção
```bash
# 1. Master final Rec.709 SDR (+faststart, áudio -16 LUFS / -1.0 dBTP)
ffmpeg -nostdin -y -i media-studio/renders/raw.mp4 \
  -vf "setparams=color_primaries=bt709:color_trc=bt709:colorspace=bt709:range=tv" \
  -c:v libx264 -preset slow -crf 18 -pix_fmt yuv420p \
  -colorspace bt709 -color_primaries bt709 -color_trc bt709 -color_range tv \
  -af "loudnorm=I=-16:TP=-1.0:LRA=7" \
  -c:a aac -b:a 192k -ar 48000 -movflags +faststart \
  media-studio/out/master_rec709.mp4

# 2. Conferir tags reais de cor, fps e dimensões com ffprobe
ffprobe -v error -show_entries stream=codec_name,width,height,r_frame_rate,pix_fmt,color_space,color_primaries,color_transfer \
  -show_entries format=duration,size -of json media-studio/out/master_rec709.mp4

# 3. Recorte exato de 3s para --video-reference (re-encode limpo sem keyframe drop)
ffmpeg -nostdin -y -ss 00:00:01 -t 3 -i media-studio/renders/omni_clip_bt709.mp4 \
  -vf "scale=1280:720:force_original_aspect_ratio=decrease,fps=24" \
  -c:v libx264 -crf 18 -pix_fmt yuv420p -an media-studio/renders/ref_3s.mp4

# 4. Contact sheet 4x2 (1 fps) para revisão rápida
ffmpeg -nostdin -y -i media-studio/out/master_rec709.mp4 \
  -vf "fps=1,scale=480:-2,tile=4x2" -frames:v 1 media-studio/renders/contact_sheet.png

# 5. Áudio estático in-app (MP3 mono 44.1 kHz CBR 64 kbps, -18 LUFS voz / -20 LUFS SFX, sem tags/Xing)
ffmpeg -nostdin -y -i media-studio/raw/fala.wav \
  -af "silenceremove=start_periods=1:start_threshold=-45dB,areverse,silenceremove=start_periods=1:start_threshold=-45dB,areverse,loudnorm=I=-18:TP=-1.5:LRA=7" \
  -ac 1 -ar 44100 -c:a libmp3lame -b:a 64k -map_metadata -1 -id3v2_version 0 -write_xing 0 \
  media-studio/out/fala_inapp.mp3
```

### 6.6 Validação visual obrigatória (QuickTime Gamma Bug)
- Vídeo SDR deve sair sempre com **`yuv420p` e tags explícitas Rec.709** (`bt709`).
- O **QuickTime / AVFoundation** no macOS aplica um fator de gama ~`1.96`, deixando vídeos Rec.709 lavados ou excessivamente claros em comparação ao **Google Chrome** e players web/mobile.
- **Regra absoluta:** **nunca faça color grading nem aprove vídeo pelo QuickTime.** Valide sempre abrindo o MP4 no **Google Chrome**, inspecionando os metadados com **`ffprobe`** e revisando os quadros-chave gerados por `npx --yes hyperframes@0.10.43 snapshot --review`.

---

## 7. Higiene de Máquina e Segurança

1. **Concorrência de RAM (Mac 16 GB):** execute **apenas 1 processo pesado por vez** (`hyperframes render`, Blender, `./mvnw verify`, `./mvnw -Pe2e verify`). Feche abas e previews pesados durante o render e, quando houver risco de concorrência com builds/testes do repositório na raiz, respeite o lock `.claude/locks/duora-pesado.lock` descrito em [`docs/gates-de-merge.md`](gates-de-merge.md).
2. **Limpeza obrigatória de `.hyperframes/` antes de `gitleaks` ou commit:** o comando `hyperframes check` / `render` cria `.hyperframes/cache/check.json`, que grava hashes hexadecimais longos (`{"key": "..."}`) capazes de disparar falso positivo `generic-api-key` no `gitleaks dir .` (inclusive em pastas ignoradas pelo Git). **Apague `.hyperframes/`** assim que concluir e validar o render:
   ```bash
   find . -maxdepth 4 -name '.hyperframes' -type d -prune -exec rm -rf {} +
   ```
3. **Zero vazamentos e higiene de Git:**
   - **Nunca** commite chaves de API, arquivos `.env`, tokens, credenciais ou caminhos pessoais absolutos (como prefixo de diretório home de usuário).
   - **Nunca** inclua brutos pesados (`raw/`), arquivos `.wav` intermediários ou renders temporários em commits fora do escopo autorizado.
