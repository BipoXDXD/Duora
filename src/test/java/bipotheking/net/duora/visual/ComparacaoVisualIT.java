package bipotheking.net.duora.visual;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Path;
import java.util.stream.Stream;
import org.junit.jupiter.api.DynamicTest;
import org.junit.jupiter.api.TestFactory;

/**
 * Todos os casos do motor 3D (22 do terraço + 6 da praia) e das telas em inglês (6): obrigatórios
 * no perfil visual.
 */
class ComparacaoVisualIT {

  // Digests dos manifestos auditados, não calculados a partir do HEAD.
  private static final String MANIFESTO_DO_MOTOR_3D =
      "16d2e1893cef11aea85d9ec1d2303bb568122304d4863f9cea8ffd4b9af75a0c";
  // Entra com as seis capturas em inglês, geradas no job visual da CI.
  private static final String MANIFESTO_DO_INGLES = "pendente";

  @TestFactory
  Stream<DynamicTest> capturasDeDepoisBatemComAsDeAntes() throws IOException {
    return comparacoes(Path.of("src/test/resources/visual/motor-3d"), MANIFESTO_DO_MOTOR_3D, 28);
  }

  @TestFactory
  Stream<DynamicTest> telasEmInglesBatemComAsDeAntes() throws IOException {
    return comparacoes(Path.of("src/test/resources/visual/ingles"), MANIFESTO_DO_INGLES, 6);
  }

  private static Stream<DynamicTest> comparacoes(
      Path referencia, String digestDoManifesto, int quantidade) throws IOException {
    Path manifesto = referencia.resolve("antes.sha256");
    assertEquals(
        digestDoManifesto,
        ReferenciasVisuais.sha256(manifesto),
        "o manifesto visual de referência foi alterado");
    Path depois = Path.of(System.getProperty("visual.saida", "target/visual-capturas"));
    return ReferenciasVisuais.listar(referencia.resolve("antes"), manifesto, quantidade).stream()
        .map(antes -> {
          String nome = antes.getFileName().toString();
          return DynamicTest.dynamicTest(
              nome,
              () -> {
                var resultado =
                    ComparadorDeCapturas.comparar(
                        antes, depois.resolve(nome), depois.resolve("diff").resolve(nome));
                assertTrue(resultado.passa(), nome + ": " + resultado);
              });
        });
  }
}
