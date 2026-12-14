package bipotheking.net.duora.web;

import java.nio.file.Path;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import org.springframework.core.io.Resource;

/**
 * Onde as imagens processadas ficam guardadas, as variantes de cada uma sob o mesmo id. A categoria
 * separa os donos ({@code perfil}) e precisa casar com {@code ^[a-z]+$}; fora disso, {@link
 * IllegalArgumentException}. Falha de disco vira {@link java.io.UncheckedIOException}.
 */
public interface ArmazemDeImagens {

  /**
   * Move as variantes geradas para o armazém, substituindo as que houver com o mesmo id. Os
   * temporários de {@code imagem} deixam de existir; fechá-la depois continua seguro.
   */
  void guardar(String categoria, UUID id, ImagemProcessada imagem);

  /**
   * Move uma variante avulsa de {@code origem} para o armazém com permissão 0600 e rename atômico,
   * substituindo se já existir.
   */
  void guardarVariante(String categoria, UUID id, Variante variante, Path origem);

  /** A variante guardada, ou vazio se não existe. */
  Optional<Resource> ler(String categoria, UUID id, Variante variante);

  /** Apaga todas as variantes. Idempotente: id ausente não é erro. */
  void apagar(String categoria, UUID id);

  /**
   * Copia as duas variantes ({@code nitida} e {@code borrada}) de {@code categoriaOrigem} para
   * {@code categoriaDestino}. Idempotente. Devolve {@code false} se a origem não existir (sem
   * deixar cópia parcial no destino).
   */
  boolean copiar(String categoriaOrigem, String categoriaDestino, UUID id);

  /**
   * Uma página dos ids guardados antes de {@code limite} (mtime estritamente anterior), em ordem
   * crescente do id como texto (a mesma do {@code uuid} do Postgres), começando depois do cursor
   * {@code depoisDe} (nulo = do começo). Quem varre pede a próxima página com o último id recebido
   * até ela vir vazia.
   *
   * @param maximo tamanho da página, positivo
   */
  List<UUID> guardadasAntesDe(
      String categoria, Instant limite, @Nullable UUID depoisDe, int maximo);
}
