package bipotheking.net.duora.csam;

import bipotheking.net.duora.web.ImagemProcessada;
import java.util.UUID;

/**
 * Porta acionada quando há correspondência confirmada de hash CSAM: preserva o material isolado,
 * suspende a conta imediatamente e abre caso automático para reporte oficial.
 */
public interface RespostaACsam {

  void registrar(UUID contaSuspeitaId, ImagemProcessada imagem, String classificacao);
}
