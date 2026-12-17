package bipotheking.net.duora.piloto.infra;

import static org.assertj.core.api.Assertions.assertThat;

import bipotheking.net.duora.conta.ContasDeTeste;
import bipotheking.net.duora.conta.ContasDeTeste.ContaDeTeste;
import bipotheking.net.duora.conta.EstadoConta;
import bipotheking.net.duora.piloto.dominio.RepositorioDeConfiguracao.ValoresDaConfiguracao;
import bipotheking.net.duora.web.BancoDeTeste;
import java.time.Instant;
import java.time.LocalDate;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

class ConfiguracaoDoPilotoJdbcTest extends BancoDeTeste {

  private static final LocalDate NASCIMENTO = LocalDate.of(1992, 6, 15);

  @Autowired private ConfiguracaoDoPilotoJdbc repositorio;
  @Autowired private ContasDeTeste contas;

  @Test
  void alterarCadaConfiguracaoPreservaAsOutrasDuasColunas() {
    ContaDeTeste admin = contas.criar(EstadoConta.ATIVA, NASCIMENTO);
    Instant t1 = INICIO;
    Instant t2 = INICIO.plusSeconds(10);
    Instant t3 = INICIO.plusSeconds(20);
    Instant t4 = INICIO.plusSeconds(30);

    assertThat(repositorio.ler()).isEmpty();

    // Inserção inicial via revelação gradual (cadastro=false, maximo=7, revelacao=true).
    repositorio.salvarRevelacaoGradual(true, false, 7, t1, admin.id());
    assertThat(repositorio.ler()).contains(new ValoresDaConfiguracao(false, 7, true));

    // Alterar cadastro não sobrescreve maximo=7 nem revelacao=true com os defaults passados.
    repositorio.salvarCadastro(true, 25, false, t2, admin.id());
    assertThat(repositorio.ler()).contains(new ValoresDaConfiguracao(true, 7, true));

    // Alterar capacidade não sobrescreve cadastro=true nem revelacao=true com os defaults passados.
    repositorio.salvarCapacidade(12, false, false, t3, admin.id());
    assertThat(repositorio.ler()).contains(new ValoresDaConfiguracao(true, 12, true));

    // Alterar revelação gradual não sobrescreve cadastro=true nem maximo=12 com os defaults
    // passados.
    repositorio.salvarRevelacaoGradual(false, false, 1, t4, admin.id());
    assertThat(repositorio.ler()).contains(new ValoresDaConfiguracao(true, 12, false));
  }
}
