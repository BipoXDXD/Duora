package bipotheking.net.duora.conta.dominio;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

/**
 * Regra da verificação de idade, com limiares fixos em código: aprova pela selfie com faixa a
 * partir de {@value #IDADE_DE_APROVACAO} anos, recusa com faixa toda abaixo de 18 e exige confiança
 * mínima de {@value #CONFIANCA_MINIMA}. Confiança inválida ({@code NaN}) nunca passa do mínimo.
 */
public final class DecisaoDeIdade {

  public static final int IDADE_DE_APROVACAO = 21;
  public static final double CONFIANCA_MINIMA = 90.0;

  /** Mesma maioridade de {@link Idade#maiorDeIdade}: a faixa toda abaixo dela recusa. */
  private static final int MAIORIDADE = 18;

  private DecisaoDeIdade() {}

  /**
   * Decide pela estimativa facial: prova não concluída, com confiança abaixo do mínimo ou sem faixa
   * → {@code REPETIR}; faixa toda abaixo de 18 → {@code RECUSADA}; faixa toda a partir de {@value
   * #IDADE_DE_APROVACAO} → {@code APROVADA}; o resto → {@code DUVIDA}.
   */
  public static ResultadoDaVerificacao pelaSelfie(ResultadoDaProva prova) {
    Optional<FaixaEstimada> faixa = prova.faixa();
    if (!concluidaComConfianca(prova) || faixa.isEmpty()) {
      return ResultadoDaVerificacao.REPETIR;
    }
    if (faixa.get().alta() < MAIORIDADE) {
      return ResultadoDaVerificacao.RECUSADA;
    }
    if (faixa.get().baixa() >= IDADE_DE_APROVACAO) {
      return ResultadoDaVerificacao.APROVADA;
    }
    return ResultadoDaVerificacao.DUVIDA;
  }

  /**
   * A prova pode acompanhar o documento: concluída, com confiança mínima, faixa e imagem de
   * referência.
   */
  public static boolean provaServeParaDocumento(ResultadoDaProva prova) {
    return concluidaComConfianca(prova)
        && prova.faixa().isPresent()
        && prova.referencia().isPresent();
  }

  /**
   * Decide pelo documento, nesta ordem:
   *
   * <ol>
   *   <li>não aceito ou sem datas → {@code REPETIR};
   *   <li>rosto não confere → {@code DUVIDA};
   *   <li>todas as datas com menos de 18 anos em {@code hoje} → {@code RECUSADA};
   *   <li>alguma data com menos de 18 anos (ex.: ambiguidade {@code DD/MM} vs {@code MM/DD}) →
   *       {@code DUVIDA};
   *   <li>todas com 18+ anos e {@code declarada} entre as datas → {@code APROVADA}; senão → {@code
   *       DUVIDA}.
   * </ol>
   */
  public static ResultadoDaVerificacao peloDocumento(
      LocalDate declarada, ResultadoDoDocumento documento, LocalDate hoje) {
    List<LocalDate> datas = documento.datasDeNascimento();
    if (!documento.documentoAceito() || datas.isEmpty()) {
      return ResultadoDaVerificacao.REPETIR;
    }
    if (!documento.rostoConfere()) {
      return ResultadoDaVerificacao.DUVIDA;
    }
    if (datas.stream().allMatch(data -> !Idade.maiorDeIdade(data, hoje))) {
      return ResultadoDaVerificacao.RECUSADA;
    }
    if (datas.stream().anyMatch(data -> !Idade.maiorDeIdade(data, hoje))) {
      return ResultadoDaVerificacao.DUVIDA;
    }
    return datas.contains(declarada)
        ? ResultadoDaVerificacao.APROVADA
        : ResultadoDaVerificacao.DUVIDA;
  }

  /** {@code >=} deixa {@code NaN} de fora, ao contrário de negar um {@code <}. */
  private static boolean concluidaComConfianca(ResultadoDaProva prova) {
    return prova.situacao() == SituacaoDaProva.CONCLUIDA && prova.confianca() >= CONFIANCA_MINIMA;
  }
}
