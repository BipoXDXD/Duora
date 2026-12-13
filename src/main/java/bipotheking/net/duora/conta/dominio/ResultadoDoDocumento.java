package bipotheking.net.duora.conta.dominio;

import java.time.LocalDate;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * O que a conferência do documento devolveu. O {@code toString} esconde as datas de nascimento.
 *
 * @param documentoAceito o fornecedor leu o documento e o considerou legível
 * @param datasDeNascimento datas candidatas lidas no documento (mais de uma quando numérica
 *     ambígua)
 * @param rostoConfere o rosto do documento é o da selfie
 */
public record ResultadoDoDocumento(
    boolean documentoAceito, List<LocalDate> datasDeNascimento, boolean rostoConfere) {

  public ResultadoDoDocumento {
    Objects.requireNonNull(datasDeNascimento, "datasDeNascimento");
    datasDeNascimento = List.copyOf(datasDeNascimento);
  }

  public ResultadoDoDocumento(
      boolean documentoAceito, Optional<LocalDate> dataDeNascimento, boolean rostoConfere) {
    this(
        documentoAceito,
        Objects.requireNonNull(dataDeNascimento, "dataDeNascimento")
            .map(List::of)
            .orElseGet(List::of),
        rostoConfere);
  }

  /** Retorna a data única lida quando não há ambiguidade; vazio se ausente ou ambígua. */
  public Optional<LocalDate> dataDeNascimento() {
    return datasDeNascimento.size() == 1
        ? Optional.of(datasDeNascimento.getFirst())
        : Optional.empty();
  }

  @Override
  public String toString() {
    return "ResultadoDoDocumento[documentoAceito="
        + documentoAceito
        + ", datasDeNascimento=***, rostoConfere="
        + rostoConfere
        + "]";
  }
}
