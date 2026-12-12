package bipotheking.net.duora.conta;

import bipotheking.net.duora.nucleo.CodigoDeErro;
import bipotheking.net.duora.nucleo.ErroDeNegocio;
import bipotheking.net.duora.nucleo.TipoDeErro;

/** Recusa do idioma do site que chega no corpo de um pedido. */
public enum CodigoIdioma implements CodigoDeErro {
  IDIOMA_INVALIDO(TipoDeErro.ENTRADA_INVALIDA, "Idioma inválido", "Escolha inglês ou português.");

  private final TipoDeErro tipo;
  private final String titulo;
  private final String mensagem;

  CodigoIdioma(TipoDeErro tipo, String titulo, String mensagem) {
    this.tipo = tipo;
    this.titulo = titulo;
    this.mensagem = mensagem;
  }

  @Override
  public TipoDeErro tipo() {
    return tipo;
  }

  @Override
  public String titulo() {
    return titulo;
  }

  /** A recusa com a mensagem do contrato. */
  public ErroDeNegocio erro() {
    return new ErroDeNegocio(this, mensagem);
  }
}
