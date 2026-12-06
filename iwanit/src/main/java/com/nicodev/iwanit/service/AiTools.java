package com.nicodev.iwanit.service;

import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.tool.annotation.ToolParam;
import org.springframework.stereotype.Component;

@Component
public class AiTools {

  public record AddressValidation(boolean valid, String countryCode, String postalCode, String reason) {
  }

  private static final Set<String> ISO_COUNTRIES = Set.of(Locale.getISOCountries());

  private static final Map<String, Pattern> POSTAL_CODE_PATTERNS = Map.of(
      "ES", Pattern.compile("(0[1-9]|[1-4]\\d|5[0-2])\\d{3}"),
      "PT", Pattern.compile("\\d{4}-\\d{3}"),
      "FR", Pattern.compile("\\d{5}"),
      "DE", Pattern.compile("\\d{5}"),
      "IT", Pattern.compile("\\d{5}"));

  @Tool(description = """
      Valida un país y un código postal. Úsalo siempre antes de dar por buena una dirección.
      Devuelve valid=true/false y, si no es válido, el motivo.""")
  public AddressValidation validateAddress(
      @ToolParam(description = "Código de país ISO 3166-1 alfa-2, p. ej. ES, PT, FR") String countryCode,
      @ToolParam(description = "Código postal tal como lo escribió el usuario, p. ej. 28013") String postalCode) {

    String cc = countryCode.trim().toUpperCase(Locale.ROOT);
    String cp = postalCode.trim();

    if (!ISO_COUNTRIES.contains(cc)) {
      return new AddressValidation(false, cc, cp, "Código de país desconocido: " + countryCode);
    }

    Pattern pattern = POSTAL_CODE_PATTERNS.get(cc);
    if (pattern == null) {
      return new AddressValidation(false, cc, cp, "No hay validación de código postal para " + cc);
    }

    return pattern.matcher(cp).matches()
        ? new AddressValidation(true, cc, cp, null)
        : new AddressValidation(false, cc, cp, "Formato de código postal no válido para " + cc);
  }
}
