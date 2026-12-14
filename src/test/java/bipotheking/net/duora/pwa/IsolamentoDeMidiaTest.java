package bipotheking.net.duora.pwa;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.fail;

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
          "media-studio/out/video.mp4",
          "media-studio/renders/final.mp4",
          "media-studio/node_modules/pkg/index.js",
          "media-studio/sub/node_modules/pkg/index.js",
          "media-studio/.env",
          "media-studio/.env.local",
          ".hyperframes/cache/check.json",
          "media-studio/demo/.hyperframes/cache/check.json");

  private static final List<String> ARQUIVOS_VERSIONAVEIS =
      List.of(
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
        .as(".dockerignore deve isolar media-studio/, caches .hyperframes/ e .agents/")
        .contains("media-studio/", ".hyperframes/", "**/.hyperframes/", ".agents/");
  }

  @Test
  void manifestoExemploRegistraCamposDoPortaoFinanceiro() throws IOException {
    Path manifesto = Path.of("media-studio/manifests/manifesto-exemplo.json");
    assertThat(manifesto).as("Manifesto exemplo deve existir").isRegularFile();

    String conteudo = Files.readString(manifesto, StandardCharsets.UTF_8);
    assertThat(conteudo)
        .as("Manifesto não deve conter caminhos pessoais de usuário")
        .doesNotContain("/Users/");

    JsonNode raiz = JSON.readTree(conteudo);
    assertThat(raiz.hasNonNull("orcamento_teto_usd"))
        .as("Manifesto deve conter orcamento_teto_usd")
        .isTrue();
    assertThat(raiz.hasNonNull("aprovado_por")).as("Manifesto deve conter aprovado_por").isTrue();

    JsonNode execucoes = raiz.get("execucoes");
    assertThat(execucoes).as("Manifesto deve conter lista não vazia 'execucoes'").isNotNull();
    assertThat(execucoes.isArray()).as("'execucoes' deve ser uma lista JSON").isTrue();
    assertThat(execucoes.size()).as("'execucoes' deve ter ao menos um item").isPositive();

    JsonNode primeiraExecucao = execucoes.get(0);
    assertThat(primeiraExecucao.hasNonNull("response_id"))
        .as("Item de execucoes deve conter response_id")
        .isTrue();
    assertThat(primeiraExecucao.hasNonNull("modelo"))
        .as("Item de execucoes deve conter modelo")
        .isTrue();
    assertThat(primeiraExecucao.hasNonNull("duracao_ou_resolucao"))
        .as("Item de execucoes deve conter duracao_ou_resolucao")
        .isTrue();
    assertThat(primeiraExecucao.hasNonNull("custo_estimado_usd"))
        .as("Item de execucoes deve conter custo_estimado_usd")
        .isTrue();
    assertThat(primeiraExecucao.hasNonNull("custo_real_usd"))
        .as("Item de execucoes deve conter custo_real_usd")
        .isTrue();
  }

  @Test
  void documentacaoDeMidiaExisteSemCaminhosPessoais() throws IOException {
    for (String arquivo :
        List.of("AGENTS.md", "docs/MEDIA_PIPELINE.md", "media-studio/README.md")) {
      Path caminho = Path.of(arquivo);
      assertThat(caminho).as("Documentação %s deve existir", arquivo).isRegularFile();
      String conteudo = Files.readString(caminho, StandardCharsets.UTF_8);
      assertThat(conteudo)
          .as("Documentação %s não deve conter caminhos pessoais absolutos", arquivo)
          .doesNotContain("/Users/");
    }

    String agents = Files.readString(Path.of("AGENTS.md"), StandardCharsets.UTF_8);
    assertThat(agents)
        .contains("docs/MEDIA_PIPELINE.md")
        .contains("~/.claude/knowledge/media-video-pipeline.md");
  }

  private static ResultadoGit checkIgnore(String caminho) throws IOException, InterruptedException {
    Process git;
    try {
      git =
          new ProcessBuilder("git", "check-ignore", "--no-index", "--", caminho)
              .redirectErrorStream(true)
              .start();
    } catch (IOException semGit) {
      fail("git não encontrado no PATH: " + semGit.getMessage());
      throw semGit;
    }
    String saida = new String(git.getInputStream().readAllBytes(), StandardCharsets.UTF_8).trim();
    boolean terminou = git.waitFor(30, TimeUnit.SECONDS);
    assertThat(terminou).as("git check-ignore não terminou em 30s para %s", caminho).isTrue();
    return new ResultadoGit(git.exitValue(), saida);
  }

  private record ResultadoGit(int codigoSaida, String saida) {}
}
