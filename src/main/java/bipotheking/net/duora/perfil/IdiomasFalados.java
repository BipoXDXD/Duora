package bipotheking.net.duora.perfil;

import bipotheking.net.duora.nucleo.Idioma;
import java.util.Collections;
import java.util.EnumSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import org.jspecify.annotations.Nullable;

/**
 * Os idiomas que a pessoa fala: ao menos um, na ordem do enum. O conjunto é imutável. Não é o
 * idioma do site, que é da conta.
 */
public record IdiomasFalados(Set<Idioma> valores) {

  public IdiomasFalados {
    Objects.requireNonNull(valores, "valores");
    if (valores.isEmpty()) {
      throw new IllegalArgumentException("Idiomas falados vazios");
    }
    valores = Collections.unmodifiableSet(EnumSet.copyOf(valores));
  }

  /** Ausente, vazia, com item nulo ou repetido vira {@code IDIOMAS_INVALIDOS}. */
  public static IdiomasFalados de(@Nullable List<Idioma> brutos) {
    if (brutos == null || brutos.isEmpty() || brutos.stream().anyMatch(Objects::isNull)) {
      throw CodigoPerfil.IDIOMAS_INVALIDOS.erro();
    }
    EnumSet<Idioma> idiomas = EnumSet.copyOf(brutos);
    if (idiomas.size() != brutos.size()) {
      throw CodigoPerfil.IDIOMAS_INVALIDOS.erro();
    }
    return new IdiomasFalados(idiomas);
  }

  /** Como a tabela {@code perfil} guarda: uma coluna por idioma. */
  public static IdiomasFalados deColunas(boolean falaIngles, boolean falaPortugues) {
    EnumSet<Idioma> idiomas = EnumSet.noneOf(Idioma.class);
    if (falaIngles) {
      idiomas.add(Idioma.EN);
    }
    if (falaPortugues) {
      idiomas.add(Idioma.PT);
    }
    return new IdiomasFalados(idiomas);
  }

  public boolean fala(Idioma idioma) {
    return valores.contains(idioma);
  }

  /** Os idiomas que as duas pessoas falam; vazio se não há nenhum. */
  public Set<Idioma> emComum(IdiomasFalados outros) {
    EnumSet<Idioma> comuns = EnumSet.copyOf(valores);
    comuns.retainAll(outros.valores);
    return Collections.unmodifiableSet(comuns);
  }
}
