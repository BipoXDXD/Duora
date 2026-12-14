package bipotheking.net.duora.piloto.dominio;

import java.util.Objects;

/** Somas acumuladas do piloto usadas pelo critério de sucesso. */
public record Totais(
    long encontrosConcluidos,
    long estreantes,
    long retornaram14d,
    long feedbackSim,
    long feedbackTalvez,
    long feedbackNao,
    long denuncias,
    long denunciasResolvidas,
    long denunciasNoPrazo) {

  public Totais {
    naoNegativo(encontrosConcluidos, "encontrosConcluidos");
    naoNegativo(estreantes, "estreantes");
    naoNegativo(retornaram14d, "retornaram14d");
    naoNegativo(feedbackSim, "feedbackSim");
    naoNegativo(feedbackTalvez, "feedbackTalvez");
    naoNegativo(feedbackNao, "feedbackNao");
    naoNegativo(denuncias, "denuncias");
    naoNegativo(denunciasResolvidas, "denunciasResolvidas");
    naoNegativo(denunciasNoPrazo, "denunciasNoPrazo");
  }

  public long respostasFeedback() {
    return feedbackSim + feedbackTalvez + feedbackNao;
  }

  public Totais somar(Totais outro) {
    Objects.requireNonNull(outro, "outro");
    return new Totais(
        encontrosConcluidos + outro.encontrosConcluidos,
        estreantes + outro.estreantes,
        retornaram14d + outro.retornaram14d,
        feedbackSim + outro.feedbackSim,
        feedbackTalvez + outro.feedbackTalvez,
        feedbackNao + outro.feedbackNao,
        denuncias + outro.denuncias,
        denunciasResolvidas + outro.denunciasResolvidas,
        denunciasNoPrazo + outro.denunciasNoPrazo);
  }

  private static void naoNegativo(long valor, String nome) {
    if (valor < 0) {
      throw new IllegalArgumentException(nome + " não pode ser negativo: " + valor);
    }
  }
}
