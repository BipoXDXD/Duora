package bipotheking.net.duora.encontro;

import bipotheking.net.duora.conta.ContaId;
import bipotheking.net.duora.encontro.dominio.FaseDoEncontro.Encerrado;
import bipotheking.net.duora.encontro.dominio.RegrasDoEncontro;
import bipotheking.net.duora.game.Assento;
import bipotheking.net.duora.perfil.RelacaoParaFoto;
import java.time.Duration;
import java.time.Instant;
import java.util.Objects;
import java.util.Set;
import java.util.function.Supplier;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

/** Implementação da regra P3 sobre os registros persistidos de encontros. */
@Component
class RelacaoDeEncontroParaFoto implements RelacaoParaFoto {

  private static final Set<Assento> DOIS_ASSENTOS = Set.of(Assento.A, Assento.B);

  private final RepositorioDeEncontros encontros;
  private final TempoDasSalas tempo;
  private final Supplier<ExperimentoDeRevelacaoFoto> experimento;
  private final LimitesDoEncontro limites;

  @Autowired
  RelacaoDeEncontroParaFoto(
      RepositorioDeEncontros encontros,
      TempoDasSalas tempo,
      ObjectProvider<ExperimentoDeRevelacaoFoto> experimento,
      LimitesDoEncontro limites) {
    this(encontros, tempo, () -> experimento.getIfAvailable(() -> () -> false), limites);
  }

  RelacaoDeEncontroParaFoto(RepositorioDeEncontros encontros, TempoDasSalas tempo) {
    this(encontros, tempo, () -> () -> false, LimitesDoEncontro.PADRAO);
  }

  RelacaoDeEncontroParaFoto(
      RepositorioDeEncontros encontros,
      TempoDasSalas tempo,
      ExperimentoDeRevelacaoFoto experimento) {
    this(encontros, tempo, experimento, LimitesDoEncontro.PADRAO);
  }

  RelacaoDeEncontroParaFoto(
      RepositorioDeEncontros encontros,
      TempoDasSalas tempo,
      ExperimentoDeRevelacaoFoto experimento,
      LimitesDoEncontro limites) {
    this(encontros, tempo, () -> Objects.requireNonNull(experimento), limites);
  }

  private RelacaoDeEncontroParaFoto(
      RepositorioDeEncontros encontros,
      TempoDasSalas tempo,
      Supplier<ExperimentoDeRevelacaoFoto> experimento,
      LimitesDoEncontro limites) {
    this.encontros = Objects.requireNonNull(encontros, "encontros");
    this.tempo = Objects.requireNonNull(tempo, "tempo");
    this.experimento = Objects.requireNonNull(experimento, "experimento");
    this.limites = Objects.requireNonNull(limites, "limites");
  }

  @Override
  public boolean compartilhamEncontroAtivoOuRecente(
      ContaId quemVe, ContaId titular, Duration janela) {
    Objects.requireNonNull(quemVe, "quemVe");
    Objects.requireNonNull(titular, "titular");
    Objects.requireNonNull(janela, "janela");
    if (quemVe.equals(titular)) {
      return false;
    }
    return encontros.existeEncontroAtivoOuRecente(quemVe, titular, tempo.agora().minus(janela));
  }

  @Override
  public boolean revelacaoGradualAtivaEntre(ContaId quemVe, ContaId titular) {
    Objects.requireNonNull(quemVe, "quemVe");
    Objects.requireNonNull(titular, "titular");
    if (quemVe.equals(titular) || !experimento.get().ativo()) {
      return false;
    }
    Instant agora = tempo.agora();
    return encontros
        .ativoEntre(quemVe, titular)
        .filter(encontro -> encontro.encerradoEm().isEmpty())
        .filter(encontro -> dentroDoPrazo(encontro, agora))
        .filter(encontro ->
            encontro.retrato().consentimentoDeRevelacaoFoto().containsAll(DOIS_ASSENTOS))
        .map(encontro -> RegrasDoEncontro.marcoDeRevelacaoFotoAtingido(encontro.retrato().jogo()))
        .orElse(false);
  }

  private boolean dentroDoPrazo(EncontroGravado encontro, Instant agora) {
    return encontro
        .retrato()
        .faseNativa()
        .map(fase ->
            !(fase instanceof Encerrado)
                && RegrasDoEncontro.terminaEm(fase, limites).map(agora::isBefore).orElse(true))
        .orElse(true);
  }
}
