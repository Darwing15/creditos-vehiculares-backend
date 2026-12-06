package pe.sotomayor.creditos.credit.application.service.contract;

import java.math.BigDecimal;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.util.Locale;

/**
 * Escribe montos y plazos para el formato contractual en castellano.
 *
 * @author DarwinG
 */
final class SpanishContractNumbers {
    private static final String[] SMALL = {
            "cero", "uno", "dos", "tres", "cuatro", "cinco", "seis", "siete", "ocho", "nueve", "diez",
            "once", "doce", "trece", "catorce", "quince", "dieciséis", "diecisiete", "dieciocho", "diecinueve",
            "veinte", "veintiuno", "veintidós", "veintitrés", "veinticuatro", "veinticinco",
            "veintiséis", "veintisiete", "veintiocho", "veintinueve"
    };
    private static final String[] TENS = {
            "", "", "", "treinta", "cuarenta", "cincuenta", "sesenta", "setenta", "ochenta", "noventa"
    };
    private static final String[] HUNDREDS = {
            "", "ciento", "doscientos", "trescientos", "cuatrocientos", "quinientos",
            "seiscientos", "setecientos", "ochocientos", "novecientos"
    };

    private SpanishContractNumbers() {
    }

    static String amount(BigDecimal value) {
        return new DecimalFormat("#,##0.00", DecimalFormatSymbols.getInstance(Locale.US)).format(value);
    }

    static String solesInWords(BigDecimal value) {
        long cents = value.movePointRight(2).longValueExact();
        String whole = apocopate(integer(cents / 100));
        return whole + " con " + String.format(Locale.ROOT, "%02d/100", cents % 100);
    }

    static String integer(long number) {
        if (number < SMALL.length) {
            return SMALL[(int) number];
        }
        if (number < 100) {
            return TENS[(int) number / 10] + (number % 10 == 0 ? "" : " y " + SMALL[(int) number % 10]);
        }
        if (number == 100) {
            return "cien";
        }
        if (number < 1_000) {
            return HUNDREDS[(int) number / 100] + remainder(number % 100);
        }
        if (number < 1_000_000) {
            long thousands = number / 1_000;
            String prefix = thousands == 1 ? "mil" : apocopate(integer(thousands)) + " mil";
            return prefix + remainder(number % 1_000);
        }
        long millions = number / 1_000_000;
        String prefix = millions == 1 ? "un millón" : apocopate(integer(millions)) + " millones";
        return prefix + remainder(number % 1_000_000);
    }

    private static String remainder(long number) {
        return number == 0 ? "" : " " + integer(number);
    }

    private static String apocopate(String words) {
        if (words.endsWith("veintiuno")) {
            return words.substring(0, words.length() - "veintiuno".length()) + "veintiún";
        }
        if (words.endsWith("uno")) {
            return words.substring(0, words.length() - 3) + "un";
        }
        return words;
    }
}
