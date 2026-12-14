package bipotheking.net.duora.pwa;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * Garante o isolamento do workspace offline {@code media-studio/} e do cache {@code .hyperframes/}
 * no Git e no Docker, além da estrutura mínima versionável e do manifesto de portão financeiro.
 */
class IsolamentoDeMidiaTest {

  private static final JsonMapper JSON = JsonMapper.builder().build();

  private static final List<String> CAMINHOS_IGNORADOS_PELO_GIT =
      List.of(
          "media-studio/raw/cena.png",
          "media-studio/compositions/demo/raw/cena.png",
          "media-studio/out/video.mp4",
          "media-studio/compositions/demo/out/video.mp4",
          "media-studio/renders/final.mp4",
          "media-studio/compositions/demo/renders/final.mp4",
          "media-studio/solto.mp4",
          "media-studio/compositions/demo/frame.png",
          "media-studio/node_modules/pkg/index.js",
          "media-studio/sub/node_modules/pkg/index.js",
          "media-studio/.env",
          "media-studio/.env.local",
          "media-studio/sub/.env",
          "media-studio/compositions/demo/.env.local",
          ".env",
          ".env.local",
          ".hyperframes/cache/check.json",
          "media-studio/demo/.hyperframes/cache/check.json");

  private static final List<String> ARQUIVOS_VERSIONAVEIS =
      List.of(
          ".env.exemplo",
          "media-studio/README.md",
          "media-studio/scripts/.gitkeep",
          "media-studio/manifests/manifesto-exemplo.json");

  @Test
  void artefatosPesadosECacheDeMidiaSaoIgnoradosPeloGit() throws Exception {
    for (String caminho : CAMINHOS_IGNORADOS_PELO_GIT) {
      ResultadoGit resultado = checkIgnore(caminho);
      assertThat(resultado.codigoSaida())
          .as("Caminho %s deve ser ignorado pelo Git (saída: %s)", caminho, resultado.saida())
          .isZero();
    }
  }

  @Test
  void esqueletoVersionavelDeMediaStudioNaoEIgnoradoPeloGit() throws Exception {
    for (String arquivo : ARQUIVOS_VERSIONAVEIS) {
      Path caminho = Path.of(arquivo);
      assertThat(caminho)
          .as("Arquivo versionável %s deve existir no disco", arquivo)
          .isRegularFile();
      ResultadoGit resultado = checkIgnore(arquivo);
      assertThat(resultado.codigoSaida())
          .as(
              "Arquivo versionável %s NÃO deve ser ignorado pelo Git (saída: %s)",
              arquivo, resultado.saida())
          .isEqualTo(1);
    }
  }

  @Test
  void dockerignoreIsolaMediaStudioECacheHyperframes() throws IOException {
    Path dockerignore = Path.of(".dockerignore");
    assertThat(dockerignore).as(".dockerignore deve existir na raiz").isRegularFile();

    Set<String> regras =
        Files.readAllLines(dockerignore, StandardCharsets.UTF_8).stream()
            .map(String::trim)
            .filter(linha -> !linha.isEmpty() && !linha.startsWith("#"))
            .collect(Collectors.toSet());

    assertThat(regras)
        .as(".dockerignore deve isolar media-studio/, caches .hyperframes/, .env* e dirs locais")
        .contains(
            "media-studio/",
            ".hyperframes/",
            "**/.hyperframes/",
            ".agents/",
            "skills/",
            "CONTINUACAO.md",
            "**/.env*");

    assertThat(regras)
        .as(".dockerignore não pode reabrir media-studio/ com regra de negação")
        .noneMatch(regra -> regra.startsWith("!media-studio"));
  }

  @Test
  void manifestoExemploRegistraCamposDoPortaoFinanceiro() throws IOException {
    Path manifesto = Path.of("media-studio/manifests/manifesto-exemplo.json");
    assertThat(manifesto).as("Manifesto exemplo deve existir").isRegularFile();

    String conteudo = Files.readString(manifesto, StandardCharsets.UTF_8);
    assertSemCaminhoPessoal(conteudo, manifesto.toString());

    JsonNode raiz = JSON.readTree(conteudo);
    for (String campo :
        List.of(
            "campanha",
            "cenario",
            "aprovado_por",
            "orcamento_teto_usd",
            "gasto_acumulado_usd",
            "hard_stop_ativo",
            "spike_ab")) {
      assertCampoObrigatorio(raiz, campo, "Manifesto");
    }
    assertThat(raiz.get("aprovado_por").asString())
        .as("Manifesto de exemplo não deve vir pré-aprovado")
        .isEqualTo("pendente_aprovacao_dono");
    assertThat(raiz.get("hard_stop_ativo").asBoolean()).isTrue();

    JsonNode spike = raiz.get("spike_ab");
    for (String campo : List.of("amostras_planejadas", "custo_estimado_usd", "aprovado")) {
      assertCampoObrigatorio(spike, campo, "spike_ab");
    }
    assertThat(spike.get("aprovado").asBoolean()).isFalse();

    JsonNode execucoes = raiz.get("execucoes");
    assertThat(execucoes).as("Manifesto deve conter lista não vazia 'execucoes'").isNotNull();
    assertThat(execucoes.isArray()).as("'execucoes' deve ser uma lista JSON").isTrue();
    assertThat(execucoes.size()).as("'execucoes' deve ter ao menos um item").isPositive();

    JsonNode primeiraExecucao = execucoes.get(0);
    for (String campo :
        List.of(
            "id",
            "etapa",
            "modelo",
            "modo",
            "duracao_ou_resolucao",
            "status",
            "custo_estimado_usd",
            "custo_real_usd",
            "response_id",
            "arquivo_bruto",
            "arquivo_entrega",
            "revisao_visual")) {
      assertCampoObrigatorio(primeiraExecucao, campo, "execucoes[0]");
    }
  }

  @Test
  void documentacaoDeMidiaExisteSemCaminhosPessoais() throws IOException {
    String agents = Files.readString(Path.of("AGENTS.md"), StandardCharsets.UTF_8);
    assertSemCaminhoPessoal(agents, "AGENTS.md");
    assertThat(agents)
        .contains("docs/MEDIA_PIPELINE.md")
        .contains("~/.claude/knowledge/media-video-pipeline.md");

    for (String arquivo : List.of("docs/MEDIA_PIPELINE.md", "media-studio/README.md")) {
      Path caminho = Path.of(arquivo);
      assertThat(caminho).as("Documentação %s deve existir", arquivo).isRegularFile();
      assertSemCaminhoPessoal(Files.readString(caminho, StandardCharsets.UTF_8), arquivo);
    }
  }

  private static void assertCampoObrigatorio(JsonNode no, String campo, String contexto) {
    assertThat(no.hasNonNull(campo))
        .as("%s deve conter campo não nulo '%s'", contexto, campo)
        .isTrue();
  }

  private static void assertSemCaminhoPessoal(String conteudo, String origem) {
    assertThat(conteudo)
        .as("%s não deve conter caminhos pessoais absolutos", origem)
        .doesNotContain("/Users/")
        .doesNotContain("/home/");
  }

  private static ResultadoGit checkIgnore(String caminho) throws IOException, InterruptedException {
    Path arquivoSaida = Files.createTempFile("duora-check-ignore-", ".txt");
    try {
      Process git =
          new ProcessBuilder(
                  "git",
                  "-c",
                  "core.excludesFile=/dev/null",
                  "check-ignore",
                  "--no-index",
                  "--",
                  caminho)
              .redirectErrorStream(true)
              .redirectOutput(arquivoSaida.toFile())
              .start();
      boolean terminou = git.waitFor(30, TimeUnit.SECONDS);
      if (!terminou) {
        git.destroyForcibly();
        git.waitFor(5, TimeUnit.SECONDS);
      }
      assertThat(terminou).as("git check-ignore não terminou em 30s para %s", caminho).isTrue();
      String saida = Files.readString(arquivoSaida, StandardCharsets.UTF_8).trim();
      return new ResultadoGit(git.exitValue(), saida);
    } finally {
      Files.deleteIfExists(arquivoSaida);
    }
  }

  private record ResultadoGit(int codigoSaida, String saida) {}
}
