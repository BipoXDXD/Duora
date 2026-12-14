package bipotheking.net.duora.piloto.dominio;

import bipotheking.net.duora.conta.ContaId;
import java.time.Instant;
import java.util.Optional;

/** Persistência da linha única de configuração viva do piloto ({@code configuracao_piloto}). */
public interface RepositorioDeConfiguracao {

  /** Valores gravados na tabela de configuração do piloto. */
  record ValoresDaConfiguracao(
      boolean cadastroAberto, int maximoSimultaneos, boolean revelacaoGradualAtiva) {}

  Optional<ValoresDaConfiguracao> ler();

  void salvarCadastro(
      boolean cadastroAberto,
      int maximoPadrao,
      boolean revelacaoGradualPadrao,
      Instant alteradaEm,
      ContaId alteradaPor);

  void salvarCapacidade(
      int maximoSimultaneos,
      boolean cadastroAbertoPadrao,
      boolean revelacaoGradualPadrao,
      Instant alteradaEm,
      ContaId alteradaPor);

  void salvarRevelacaoGradual(
      boolean revelacaoGradualAtiva,
      boolean cadastroAbertoPadrao,
      int maximoPadrao,
      Instant alteradaEm,
      ContaId alteradaPor);
}
