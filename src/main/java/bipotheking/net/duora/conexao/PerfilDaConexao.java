package bipotheking.net.duora.conexao;

import bipotheking.net.duora.nucleo.Idioma;
import bipotheking.net.duora.perfil.Intencao;
import java.util.Collections;
import java.util.EnumSet;
import java.util.Set;
import org.jspecify.annotations.Nullable;

/**
 * Perfil consentido da conexão; não inclui conta, localização, gênero ou interesses. Os idiomas em
 * comum são os que quem vê também fala.
 */
public record PerfilDaConexao(
    String apelido,
    int idade,
    Set<Intencao> intencao,
    String bio,
    @Nullable String fotoUrl,
    @Nullable String pronomes,
    @Nullable String orientacao,
    boolean verificado,
    Set<Idioma> idiomasFalados,
    Set<Idioma> idiomasEmComum) {

  public PerfilDaConexao {
    EnumSet<Intencao> copia = EnumSet.noneOf(Intencao.class);
    copia.addAll(intencao);
    intencao = Collections.unmodifiableSet(copia);
  }

  @Override
  public String toString() {
    return "PerfilDaConexao[***]";
  }
}
