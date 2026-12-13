package bipotheking.net.duora.conta.dominio;

import java.util.Optional;

/** Porta da conferência de documento oficial (passaporte, RG, CNH ou ID) contra a selfie. */
public interface ConferenciaDeDocumento {

  /**
   * Lê o documento e compara o rosto dele com a selfie. Nenhuma imagem é guardada.
   *
   * @param tipo tipo de documento enviado ({@link TipoDeDocumento})
   * @param frente página da foto (passaporte) ou frente do documento
   * @param verso verso do documento, vazio quando {@code !tipo.exigeVerso()}
   * @param selfie imagem de referência da prova de vida
   * @throws FornecedorIndisponivel se o fornecedor falhar
   */
  ResultadoDoDocumento conferir(
      TipoDeDocumento tipo, Imagem frente, Optional<Imagem> verso, Imagem selfie);
}
