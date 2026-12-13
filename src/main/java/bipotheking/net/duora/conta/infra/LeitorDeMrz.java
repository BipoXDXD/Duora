package bipotheking.net.duora.conta.infra;

import java.time.DateTimeException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import org.jspecify.annotations.Nullable;

/** Leitor de data de nascimento em zona legível por máquina (ICAO 9303: TD1, TD2 e TD3). */
final class LeitorDeMrz {

  private static final LocalDate PRIMEIRO_NASCIMENTO = LocalDate.of(1900, 1, 1);
  private static final int[] PESOS = {7, 3, 1};
  private static final int TAMANHO_TD1 = 30;
  private static final int TAMANHO_TD2 = 36;
  private static final int TAMANHO_TD3 = 44;

  private LeitorDeMrz() {}

  static Optional<LocalDate> lerDataDeNascimento(@Nullable List<String> linhas, LocalDate hoje) {
    Objects.requireNonNull(hoje, "hoje");
    if (linhas == null || linhas.isEmpty()) {
      return Optional.empty();
    }
    List<String> linhasLimpas = new ArrayList<>(linhas.size());
    for (String linha : linhas) {
      if (linha != null) {
        String limpa = removerEspacos(linha);
        if (!limpa.isEmpty()) {
          linhasLimpas.add(limpa);
        }
      }
    }
    if (linhasLimpas.isEmpty()) {
      return Optional.empty();
    }

    Set<LocalDate> candidatas = extrairEmLinhasSeparadas(linhasLimpas, hoje);
    if (candidatas.isEmpty()) {
      candidatas = extrairEmFragmentosConcatenados(linhasLimpas, hoje);
    }
    return candidatas.size() == 1 ? Optional.of(candidatas.iterator().next()) : Optional.empty();
  }

  static Optional<LocalDate> lerDataDeNascimento(@Nullable String textoBruto, LocalDate hoje) {
    Objects.requireNonNull(hoje, "hoje");
    if (textoBruto == null || textoBruto.isBlank()) {
      return Optional.empty();
    }
    return lerDataDeNascimento(textoBruto.lines().toList(), hoje);
  }

  private static Set<LocalDate> extrairEmLinhasSeparadas(List<String> linhas, LocalDate hoje) {
    Set<LocalDate> candidatas = new LinkedHashSet<>();
    int total = linhas.size();
    for (int i = 0; i < total; i++) {
      String l0 = linhas.get(i);
      if (l0.length() == TAMANHO_TD3 * 2) {
        tentarTd3(l0.substring(0, TAMANHO_TD3), l0.substring(TAMANHO_TD3), hoje)
            .ifPresent(candidatas::add);
      } else if (l0.length() == TAMANHO_TD2 * 2) {
        tentarTd2(l0.substring(0, TAMANHO_TD2), l0.substring(TAMANHO_TD2), hoje)
            .ifPresent(candidatas::add);
      } else if (l0.length() == TAMANHO_TD1 * 3) {
        tentarTd1(
                l0.substring(0, TAMANHO_TD1),
                l0.substring(TAMANHO_TD1, TAMANHO_TD1 * 2),
                l0.substring(TAMANHO_TD1 * 2),
                hoje)
            .ifPresent(candidatas::add);
      }
      if (i + 1 < total) {
        String l1 = linhas.get(i + 1);
        if (l0.length() == TAMANHO_TD3 && l1.length() == TAMANHO_TD3) {
          tentarTd3(l0, l1, hoje).ifPresent(candidatas::add);
        } else if (l0.length() == TAMANHO_TD2 && l1.length() == TAMANHO_TD2) {
          tentarTd2(l0, l1, hoje).ifPresent(candidatas::add);
        }
      }
      if (i + 2 < total) {
        String l1 = linhas.get(i + 1);
        String l2 = linhas.get(i + 2);
        if (l0.length() == TAMANHO_TD1
            && l1.length() == TAMANHO_TD1
            && l2.length() == TAMANHO_TD1) {
          tentarTd1(l0, l1, l2, hoje).ifPresent(candidatas::add);
        }
      }
    }
    return candidatas;
  }

  private static Set<LocalDate> extrairEmFragmentosConcatenados(
      List<String> linhas, LocalDate hoje) {
    Set<LocalDate> candidatas = new LinkedHashSet<>();
    int total = linhas.size();
    for (int i = 0; i < total; i++) {
      StringBuilder acumulado = new StringBuilder();
      for (int j = i; j < total; j++) {
        String segmento = linhas.get(j);
        if (!ehCharsetMrz(segmento)) {
          break;
        }
        acumulado.append(segmento);
        int len = acumulado.length();
        if (len == TAMANHO_TD2 * 2) {
          String bloco = acumulado.toString();
          tentarTd2(bloco.substring(0, TAMANHO_TD2), bloco.substring(TAMANHO_TD2), hoje)
              .ifPresent(candidatas::add);
        } else if (len == TAMANHO_TD3 * 2) {
          String bloco = acumulado.toString();
          tentarTd3(bloco.substring(0, TAMANHO_TD3), bloco.substring(TAMANHO_TD3), hoje)
              .ifPresent(candidatas::add);
        } else if (len == TAMANHO_TD1 * 3) {
          String bloco = acumulado.toString();
          tentarTd1(
                  bloco.substring(0, TAMANHO_TD1),
                  bloco.substring(TAMANHO_TD1, TAMANHO_TD1 * 2),
                  bloco.substring(TAMANHO_TD1 * 2),
                  hoje)
              .ifPresent(candidatas::add);
        } else if (len > TAMANHO_TD1 * 3) {
          break;
        }
      }
    }
    return candidatas;
  }

  private static Optional<LocalDate> tentarTd3(String linha1, String linha2, LocalDate hoje) {
    return extrairData(hoje, linha2, 13, linha1, linha2);
  }

  private static Optional<LocalDate> tentarTd2(String linha1, String linha2, LocalDate hoje) {
    return extrairData(hoje, linha2, 13, linha1, linha2);
  }

  private static Optional<LocalDate> tentarTd1(
      String linha1, String linha2, String linha3, LocalDate hoje) {
    return extrairData(hoje, linha2, 0, linha1, linha2, linha3);
  }

  private static Optional<LocalDate> extrairData(
      LocalDate hoje, String linhaComDatas, int inicioNasc, String... todasLinhas) {
    for (String linha : todasLinhas) {
      if (!ehCharsetMrz(linha)) {
        return Optional.empty();
      }
    }
    char sexo = linhaComDatas.charAt(inicioNasc + 7);
    if (sexo != 'M' && sexo != 'F' && sexo != '<') {
      return Optional.empty();
    }
    String nascBruto = linhaComDatas.substring(inicioNasc, inicioNasc + 6);
    char digitoNasc = linhaComDatas.charAt(inicioNasc + 6);
    String expBruta = linhaComDatas.substring(inicioNasc + 8, inicioNasc + 14);
    char digitoExp = linhaComDatas.charAt(inicioNasc + 14);

    if (!somenteDigitos(nascBruto)
        || !digitoVerificadorValido(nascBruto, digitoNasc)
        || !somenteDigitos(expBruta)
        || !digitoVerificadorValido(expBruta, digitoExp)
        || !ehDataExpiracaoValida(expBruta)) {
      return Optional.empty();
    }
    return resolverNascimento(nascBruto, hoje);
  }

  private static Optional<LocalDate> resolverNascimento(String yymmdd, LocalDate hoje) {
    int yy = Integer.parseInt(yymmdd.substring(0, 2));
    int mm = Integer.parseInt(yymmdd.substring(2, 4));
    int dd = Integer.parseInt(yymmdd.substring(4, 6));

    Optional<LocalDate> cand2000 = tentarData(2000 + yy, mm, dd);
    if (cand2000.isPresent() && !cand2000.get().isAfter(hoje)) {
      LocalDate data = cand2000.get();
      return data.isBefore(PRIMEIRO_NASCIMENTO) ? Optional.empty() : Optional.of(data);
    }

    Optional<LocalDate> cand1900 = tentarData(1900 + yy, mm, dd);
    if (cand1900.isPresent()) {
      LocalDate data = cand1900.get();
      if (!data.isBefore(PRIMEIRO_NASCIMENTO) && !data.isAfter(hoje)) {
        return Optional.of(data);
      }
    }
    return Optional.empty();
  }

  private static boolean ehDataExpiracaoValida(String yymmdd) {
    int yy = Integer.parseInt(yymmdd.substring(0, 2));
    int mm = Integer.parseInt(yymmdd.substring(2, 4));
    int dd = Integer.parseInt(yymmdd.substring(4, 6));
    return tentarData(2000 + yy, mm, dd).isPresent();
  }

  private static Optional<LocalDate> tentarData(int ano, int mes, int dia) {
    if (mes < 1 || mes > 12 || dia < 1 || dia > 31) {
      return Optional.empty();
    }
    try {
      return Optional.of(LocalDate.of(ano, mes, dia));
    } catch (DateTimeException e) {
      return Optional.empty();
    }
  }

  private static boolean digitoVerificadorValido(String campo, char digitoEsperado) {
    if (digitoEsperado < '0' || digitoEsperado > '9') {
      return false;
    }
    int soma = 0;
    for (int i = 0; i < campo.length(); i++) {
      int valor = valorIcao(campo.charAt(i));
      if (valor < 0) {
        return false;
      }
      soma += valor * PESOS[i % PESOS.length];
    }
    return (soma % 10) == (digitoEsperado - '0');
  }

  private static int valorIcao(char c) {
    if (c >= '0' && c <= '9') {
      return c - '0';
    }
    if (c >= 'A' && c <= 'Z') {
      return c - 'A' + 10;
    }
    return c == '<' ? 0 : -1;
  }

  private static boolean ehCharsetMrz(String texto) {
    if (texto.isEmpty()) {
      return false;
    }
    for (int i = 0; i < texto.length(); i++) {
      char c = texto.charAt(i);
      if (!((c >= 'A' && c <= 'Z') || (c >= '0' && c <= '9') || c == '<')) {
        return false;
      }
    }
    return true;
  }

  private static boolean somenteDigitos(String texto) {
    for (int i = 0; i < texto.length(); i++) {
      char c = texto.charAt(i);
      if (c < '0' || c > '9') {
        return false;
      }
    }
    return true;
  }

  private static String removerEspacos(String texto) {
    StringBuilder sb = new StringBuilder(texto.length());
    for (int i = 0; i < texto.length(); i++) {
      char c = texto.charAt(i);
      if (!Character.isWhitespace(c)) {
        sb.append(c);
      }
    }
    return sb.toString();
  }
}
