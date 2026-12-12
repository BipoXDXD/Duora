package bipotheking.net.duora.conta;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import bipotheking.net.duora.conta.ContasDeTeste.ContaDeTeste;
import bipotheking.net.duora.nucleo.Idioma;
import bipotheking.net.duora.web.BancoDeTeste;
import bipotheking.net.duora.web.MesmaOrigem;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/** A escolha de idioma da pessoa com sessão: {@code PUT /api/conta/idioma} e o campo no GET. */
class IdiomaDaContaApiTest extends BancoDeTeste {

  private static final int TROCAS_POR_HORA = 30;

  @Autowired private ContasDeTeste contas;
  @Autowired private IdiomaDaConta idiomas;

  @Test
  void trocaOIdiomaEOGetDevolveONovo() throws Exception {
    ContaDeTeste conta = contas.criarAtiva();
    ContaDeTeste outra = contas.criarAtiva();

    trocar("{\"idioma\":\"en\"}", cookieDe(conta)).andExpect(status().isNoContent());

    mvc.perform(get("/api/conta").cookie(cookieDe(conta)))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.idioma").value("en"));
    assertThat(idiomas.de(outra.id())).isEqualTo(Idioma.PT);
  }

  @Test
  void quemAindaNaoConcluiuOCadastroTambemTroca() throws Exception {
    ContaDeTeste conta = contas.criar(EstadoConta.PENDENTE, null);

    trocar("{\"idioma\":\"en\"}", cookieDe(conta)).andExpect(status().isNoContent());

    assertThat(idiomas.de(conta.id())).isEqualTo(Idioma.EN);
  }

  @ParameterizedTest
  @ValueSource(strings = {"{\"idioma\":\"fr\"}", "{\"idioma\":\"EN\"}", "{\"idioma\":null}", "{}"})
  void valorForaDaListaERecusadoSemMudarNada(String corpo) throws Exception {
    ContaDeTeste conta = contas.criarAtiva();

    trocar(corpo, cookieDe(conta))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.codigo").value("IDIOMA_INVALIDO"))
        .andExpect(jsonPath("$.mensagem").value("Escolha inglês ou português."));

    assertThat(idiomas.de(conta.id())).isEqualTo(Idioma.PT);
  }

  @Test
  void aRecusaSaiEmInglesParaQuemUsaInglesNoSite() throws Exception {
    ContaDeTeste conta = contas.criarAtiva();

    trocar("{\"idioma\":\"fr\"}", cookieDe(conta), new Cookie("idioma", "en"))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.mensagem").value("Choose English or Portuguese."));
  }

  @Test
  void trocasDemaisEsperam() throws Exception {
    ContaDeTeste conta = contas.criarAtiva();
    for (int i = 0; i < TROCAS_POR_HORA; i++) {
      trocar("{\"idioma\":\"en\"}", cookieDe(conta)).andExpect(status().isNoContent());
    }

    trocar("{\"idioma\":\"pt\"}", cookieDe(conta)).andExpect(status().isTooManyRequests());

    assertThat(idiomas.de(conta.id())).isEqualTo(Idioma.EN);
  }

  @Test
  void semSessaoRecebe401() throws Exception {
    mvc.perform(pedido("{\"idioma\":\"en\"}")).andExpect(status().isUnauthorized());
  }

  private ResultActions trocar(String corpo, Cookie... cookies) throws Exception {
    return mvc.perform(pedido(corpo).cookie(cookies));
  }

  private static MockHttpServletRequestBuilder pedido(String corpo) {
    return put("/api/conta/idioma")
        .header(MesmaOrigem.CABECALHO, "1")
        .contentType(MediaType.APPLICATION_JSON)
        .content(corpo);
  }

  private static Cookie cookieDe(ContaDeTeste conta) {
    String[] partes = conta.cookie().split("=", 2);
    return new Cookie(partes[0], partes[1]);
  }
}
