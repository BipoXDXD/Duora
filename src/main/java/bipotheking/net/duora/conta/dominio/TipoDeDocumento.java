package bipotheking.net.duora.conta.dominio;

/** Documento oficial aceito na conferência manual/automática da faixa de dúvida. */
public enum TipoDeDocumento {
  /** Passaporte: página da foto e zona legível por máquina (MRZ), sem verso obrigatório. */
  PASSAPORTE(false),
  /** Documento nacional de identidade ou CNH com frente e verso. */
  IDENTIDADE(true);

  private final boolean exigeVerso;

  TipoDeDocumento(boolean exigeVerso) {
    this.exigeVerso = exigeVerso;
  }

  public boolean exigeVerso() {
    return exigeVerso;
  }
}
