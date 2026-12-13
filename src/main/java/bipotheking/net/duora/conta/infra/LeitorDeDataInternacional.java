package bipotheking.net.duora.conta.infra;

import java.text.Normalizer;
import java.time.DateTimeException;
import java.time.LocalDate;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.jspecify.annotations.Nullable;

/** Interpreta datas de nascimento internacionais e preserva ambiguidades DD/MM vs MM/DD. */
final class LeitorDeDataInternacional {

  private static final LocalDate PRIMEIRO_NASCIMENTO = LocalDate.of(1900, 1, 1);
  private static final Pattern COMBINING_MARKS = Pattern.compile("\\p{M}+");

  private static final Pattern ISO_COMPACTO = Pattern.compile("^(\\d{4})(\\d{2})(\\d{2})$");
  private static final Pattern ISO_SEPARADO =
      Pattern.compile(
          "^(\\d{4})\\s*[-/.]\\s*(\\d{1,2})\\s*[-/.]\\s*(\\d{1,2})"
              + "(?:T\\d{2}:\\d{2}(?::\\d{2}(?:\\.\\d+)?)?(?:Z|[+-]\\d{2}:?\\d{2})?)?$");

  private static final String MES_EXPR = "([A-Z]+)\\.?(?:\\s*/\\s*([A-Z]+)\\.?)?";
  private static final String SEP = "(?:\\s*[-/.,]\\s*|\\s+)";
  private static final String SEP_DM = "(?:\\s*[-/.,]\\s*|\\s+(?:DE\\s+)?)";
  private static final String SEP_MY = "(?:\\s*[-/.,]\\s*|\\s+(?:DEL?\\s+)?)";

  private static final Pattern TEXTO_DMY =
      Pattern.compile("^(\\d{1,2})" + SEP_DM + MES_EXPR + SEP_MY + "(\\d{4})$");
  private static final Pattern TEXTO_MDY =
      Pattern.compile("^" + MES_EXPR + SEP + "(\\d{1,2})" + SEP + "(\\d{4})$");
  private static final Pattern TEXTO_YMD =
      Pattern.compile("^(\\d{4})" + SEP + MES_EXPR + SEP + "(\\d{1,2})$");

  private static final Pattern NUMERICA =
      Pattern.compile("^(\\d{1,2})(?:\\s*[-/.]\\s*|\\s+)(\\d{1,2})(?:\\s*[-/.]\\s*|\\s+)(\\d{4})$");

  private static final Map<String, Integer> MESES =
      Map.ofEntries(
          // Janeiro (1)
          Map.entry("JAN", 1),
          Map.entry("JANUARY", 1),
          Map.entry("JANEIRO", 1),
          Map.entry("ENE", 1),
          Map.entry("ENERO", 1),
          Map.entry("JANV", 1),
          Map.entry("JANVIER", 1),
          Map.entry("JANUAR", 1),
          Map.entry("JANNER", 1),
          Map.entry("GEN", 1),
          Map.entry("GENN", 1),
          Map.entry("GENNAIO", 1),
          // Fevereiro (2)
          Map.entry("FEB", 2),
          Map.entry("FEBRUARY", 2),
          Map.entry("FEV", 2),
          Map.entry("FEVEREIRO", 2),
          Map.entry("FEBRERO", 2),
          Map.entry("FEVR", 2),
          Map.entry("FEVRIER", 2),
          Map.entry("FEBRUAR", 2),
          Map.entry("FEBB", 2),
          Map.entry("FEBBRAIO", 2),
          // Março (3)
          Map.entry("MAR", 3),
          Map.entry("MARCH", 3),
          Map.entry("MARCO", 3),
          Map.entry("MARZO", 3),
          Map.entry("MARS", 3),
          Map.entry("MRZ", 3),
          Map.entry("MARZ", 3),
          Map.entry("MAERZ", 3),
          // Abril (4)
          Map.entry("APR", 4),
          Map.entry("APRIL", 4),
          Map.entry("ABR", 4),
          Map.entry("ABRIL", 4),
          Map.entry("AVR", 4),
          Map.entry("AVRIL", 4),
          Map.entry("APRILE", 4),
          // Maio (5)
          Map.entry("MAY", 5),
          Map.entry("MAI", 5),
          Map.entry("MAIO", 5),
          Map.entry("MAYO", 5),
          Map.entry("MAG", 5),
          Map.entry("MAGG", 5),
          Map.entry("MAGGIO", 5),
          // Junho (6)
          Map.entry("JUN", 6),
          Map.entry("JUNE", 6),
          Map.entry("JUNHO", 6),
          Map.entry("JUNIO", 6),
          Map.entry("JUIN", 6),
          Map.entry("JUNI", 6),
          Map.entry("GIU", 6),
          Map.entry("GIUG", 6),
          Map.entry("GIUGNO", 6),
          // Julho (7)
          Map.entry("JUL", 7),
          Map.entry("JULY", 7),
          Map.entry("JULHO", 7),
          Map.entry("JULIO", 7),
          Map.entry("JUI", 7),
          Map.entry("JUIL", 7),
          Map.entry("JUILLET", 7),
          Map.entry("JULI", 7),
          Map.entry("LUG", 7),
          Map.entry("LUGL", 7),
          Map.entry("LUGLIO", 7),
          // Agosto (8)
          Map.entry("AUG", 8),
          Map.entry("AUGUST", 8),
          Map.entry("AGO", 8),
          Map.entry("AGOSTO", 8),
          Map.entry("AOU", 8),
          Map.entry("AOUT", 8),
          // Setembro (9)
          Map.entry("SEP", 9),
          Map.entry("SEPT", 9),
          Map.entry("SEPTEMBER", 9),
          Map.entry("SET", 9),
          Map.entry("SETEMBRO", 9),
          Map.entry("SEPTIEMBRE", 9),
          Map.entry("SETIEMBRE", 9),
          Map.entry("SEPTEMBRE", 9),
          Map.entry("SETT", 9),
          Map.entry("SETTEMBRE", 9),
          // Outubro (10)
          Map.entry("OCT", 10),
          Map.entry("OCTOBER", 10),
          Map.entry("OUT", 10),
          Map.entry("OUTUBRO", 10),
          Map.entry("OCTUBRE", 10),
          Map.entry("OCTOBRE", 10),
          Map.entry("OKT", 10),
          Map.entry("OKTOBER", 10),
          Map.entry("OTT", 10),
          Map.entry("OTTOBRE", 10),
          // Novembro (11)
          Map.entry("NOV", 11),
          Map.entry("NOVEMBER", 11),
          Map.entry("NOVEMBRO", 11),
          Map.entry("NOVIEMBRE", 11),
          Map.entry("NOVEMBRE", 11),
          // Dezembro (12)
          Map.entry("DEC", 12),
          Map.entry("DECEMBER", 12),
          Map.entry("DEZ", 12),
          Map.entry("DEZEMBRO", 12),
          Map.entry("DIC", 12),
          Map.entry("DICIEMBRE", 12),
          Map.entry("DECEMBRE", 12),
          Map.entry("DEZEMBER", 12),
          Map.entry("DICEMBRE", 12));

  private static final int TAMANHO_MAXIMO = 200;

  private LeitorDeDataInternacional() {}

  static List<LocalDate> interpretar(@Nullable String texto, LocalDate hoje) {
    Objects.requireNonNull(hoje, "hoje");
    if (texto == null || texto.isBlank() || texto.length() > TAMANHO_MAXIMO) {
      return List.of();
    }
    String norm = normalizar(texto);

    Optional<List<LocalDate>> iso = tentarIso(norm, hoje);
    if (iso.isPresent()) {
      return iso.get();
    }

    Optional<List<LocalDate>> textual = tentarMesTextual(norm, hoje);
    if (textual.isPresent()) {
      return textual.get();
    }

    return tentarNumerica(norm, hoje);
  }

  private static Optional<List<LocalDate>> tentarIso(String texto, LocalDate hoje) {
    Matcher m = ISO_COMPACTO.matcher(texto);
    if (!m.matches()) {
      m = ISO_SEPARADO.matcher(texto);
      if (!m.matches()) {
        return Optional.empty();
      }
    }
    int ano = Integer.parseInt(m.group(1));
    int mes = Integer.parseInt(m.group(2));
    int dia = Integer.parseInt(m.group(3));
    return Optional.of(tentarData(ano, mes, dia, hoje).map(List::of).orElseGet(List::of));
  }

  private static Optional<List<LocalDate>> tentarMesTextual(String texto, LocalDate hoje) {
    Matcher dmy = TEXTO_DMY.matcher(texto);
    if (dmy.matches()) {
      return resolverMesTextual(
          Integer.parseInt(dmy.group(4)),
          dmy.group(2),
          dmy.group(3),
          Integer.parseInt(dmy.group(1)),
          hoje);
    }

    Matcher mdy = TEXTO_MDY.matcher(texto);
    if (mdy.matches()) {
      return resolverMesTextual(
          Integer.parseInt(mdy.group(4)),
          mdy.group(1),
          mdy.group(2),
          Integer.parseInt(mdy.group(3)),
          hoje);
    }

    Matcher ymd = TEXTO_YMD.matcher(texto);
    if (ymd.matches()) {
      return resolverMesTextual(
          Integer.parseInt(ymd.group(1)),
          ymd.group(2),
          ymd.group(3),
          Integer.parseInt(ymd.group(4)),
          hoje);
    }

    return Optional.empty();
  }

  private static Optional<List<LocalDate>> resolverMesTextual(
      int ano, String m1, @Nullable String m2, int dia, LocalDate hoje) {
    OptionalInt mes = resolverMes(m1, m2);
    if (mes.isEmpty()) {
      return Optional.of(List.of());
    }
    return Optional.of(
        tentarData(ano, mes.getAsInt(), dia, hoje).map(List::of).orElseGet(List::of));
  }

  private static OptionalInt resolverMes(String m1, @Nullable String m2) {
    Integer v1 = MESES.get(m1);
    if (v1 == null) {
      return OptionalInt.empty();
    }
    if (m2 != null) {
      Integer v2 = MESES.get(m2);
      if (v2 == null || !v2.equals(v1)) {
        return OptionalInt.empty();
      }
    }
    return OptionalInt.of(v1);
  }

  private static List<LocalDate> tentarNumerica(String texto, LocalDate hoje) {
    Matcher m = NUMERICA.matcher(texto);
    if (!m.matches()) {
      return List.of();
    }
    int x = Integer.parseInt(m.group(1));
    int y = Integer.parseInt(m.group(2));
    int ano = Integer.parseInt(m.group(3));

    Set<LocalDate> datas = new LinkedHashSet<>();
    tentarData(ano, y, x, hoje).ifPresent(datas::add);
    tentarData(ano, x, y, hoje).ifPresent(datas::add);
    return List.copyOf(datas);
  }

  private static Optional<LocalDate> tentarData(int ano, int mes, int dia, LocalDate hoje) {
    if (ano < PRIMEIRO_NASCIMENTO.getYear()
        || ano > hoje.getYear()
        || mes < 1
        || mes > 12
        || dia < 1
        || dia > 31) {
      return Optional.empty();
    }
    try {
      LocalDate data = LocalDate.of(ano, mes, dia);
      if (data.isBefore(PRIMEIRO_NASCIMENTO) || data.isAfter(hoje)) {
        return Optional.empty();
      }
      return Optional.of(data);
    } catch (DateTimeException e) {
      return Optional.empty();
    }
  }

  private static String normalizar(String texto) {
    String semAcento =
        COMBINING_MARKS.matcher(Normalizer.normalize(texto, Normalizer.Form.NFD)).replaceAll("");
    return semAcento.toUpperCase(Locale.ROOT).replaceAll("\\s+", " ").trim();
  }
}
