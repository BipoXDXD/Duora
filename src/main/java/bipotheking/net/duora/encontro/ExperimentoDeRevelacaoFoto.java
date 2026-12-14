package bipotheking.net.duora.encontro;

/**
 * Informa se o experimento de revelação gradual da foto no encontro está ligado na configuração do
 * piloto, permitindo que {@code encontro} leia o estado sem depender de {@code piloto}.
 */
@FunctionalInterface
public interface ExperimentoDeRevelacaoFoto {

  boolean ativo();
}
