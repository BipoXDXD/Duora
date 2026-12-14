package bipotheking.net.duora.web;

/**
 * As variantes guardadas de cada imagem: a nítida, a borrada (sem detalhe) e a suave (intermediária
 * para revelação gradual no encontro sob consentimento mútuo).
 */
public enum Variante {
  NITIDA("nitida"),
  BORRADA("borrada"),
  SUAVE("suave");

  private final String sufixo;

  Variante(String sufixo) {
    this.sufixo = sufixo;
  }

  /** Último segmento da URL da variante ({@code /api/fotos/<id>/<sufixo>}). */
  public String sufixo() {
    return sufixo;
  }
}
