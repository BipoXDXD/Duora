package bipotheking.net.duora.web;

import bipotheking.net.duora.nucleo.Idioma;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import java.util.Arrays;
import java.util.Comparator;
import java.util.Locale;
import java.util.Optional;
import java.util.regex.MatchResult;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.jspecify.annotations.Nullable;
import org.springframework.http.HttpHeaders;

/**
 * O idioma em que responder: o da página que fez o pedido; sem ele, o do primeiro cookie {@code
 * idioma}, depois o preferido do navegador entre português e inglês, depois inglês. Espelha {@code
 * escolherIdioma} de {@code idioma.ts}; os dois passam pela mesma tabela de casos ({@code
 * idioma/escolha.json}).
 */
public final class IdiomaDoPedido {

  /**
   * O idioma da página, que o site manda em cada pedido: uma aba aberta antes de outra trocar o
   * cookie segue inteira no idioma em que abriu.
   */
  static final String CABECALHO = "X-Duora-Idioma";

  private static final String NOME = "idioma";

  /** Os navegadores mandam bem menos que isto; o que passa não é preferência de ninguém. */
  private static final int MAXIMO_DO_ACCEPT_LANGUAGE = 1_024;

  /** Um item português ou inglês, com o peso opcional. Item malformado não casa e é ignorado. */
  private static final Pattern PREFERENCIA =
      Pattern.compile(
          "(pt|en)(?:-[a-z0-9]{1,8})*\\s*(?:;\\s*q\\s*=\\s*(0(?:\\.\\d{0,3})?|1(?:\\.0{0,3})?))?",
          Pattern.CASE_INSENSITIVE);

  private IdiomaDoPedido() {}

  public static Idioma de(HttpServletRequest pedido) {
    return Idioma.deCodigo(pedido.getHeader(CABECALHO))
        .or(() -> doCookie(pedido.getCookies()))
        .or(() -> doNavegador(pedido.getHeader(HttpHeaders.ACCEPT_LANGUAGE)))
        .orElse(Idioma.EN);
  }

  /**
   * O idioma do texto que a pessoa leu antes de aceitar: o da página, mesmo que outra aba já tenha
   * trocado o cookie. A página aberta antes dos dois idiomas abria em português sem o cookie, e o
   * navegador não contava.
   */
  public static Idioma doTextoLido(HttpServletRequest pedido) {
    return Idioma.deCodigo(pedido.getHeader(CABECALHO))
        .or(() -> doCookie(pedido.getCookies()))
        .orElse(Idioma.PT);
  }

  private static Optional<Idioma> doCookie(Cookie @Nullable [] cookies) {
    if (cookies == null) {
      return Optional.empty();
    }
    return Arrays.stream(cookies)
        .filter(cookie -> NOME.equals(cookie.getName()))
        .findFirst()
        .flatMap(cookie -> Idioma.deCodigo(cookie.getValue()));
  }

  /** O de maior peso; no empate, o primeiro. Peso zero recusa o idioma. */
  private static Optional<Idioma> doNavegador(@Nullable String aceitos) {
    if (aceitos == null || aceitos.length() > MAXIMO_DO_ACCEPT_LANGUAGE) {
      return Optional.empty();
    }
    return Arrays.stream(aceitos.split(","))
        .map(item -> PREFERENCIA.matcher(item.strip()))
        .filter(Matcher::matches)
        .map(Matcher::toMatchResult)
        .filter(item -> peso(item) > 0)
        .sorted(Comparator.comparingDouble(IdiomaDoPedido::peso).reversed())
        .findFirst()
        .flatMap(item -> Idioma.deCodigo(item.group(1).toLowerCase(Locale.ROOT)));
  }

  private static double peso(MatchResult item) {
    String peso = item.group(2);
    return peso == null ? 1 : Double.parseDouble(peso);
  }
}
