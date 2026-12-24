package dev.atmanirbhar;

import java.text.Normalizer;
import java.util.Locale;
import java.util.regex.Pattern;

final class Text {
    /** A 10-digit Indian mobile number in English or Hindi digits, with or without spaces and +91. */
    private static final Pattern PHONE = Pattern.compile(
            "(?<!\\p{Nd})(?:\\+?(?:91|९१)[\\s-]?|[0०])?[6-9६-९](?:[\\s-]?\\p{Nd}){9}(?!\\p{Nd})");

    private Text() {
    }

    /** Lower case, and without the nukta dot, which people often leave out: सफ़ाई and सफाई should match. */
    static String forSearch(String text) {
        return Normalizer.normalize(text, Normalizer.Form.NFKD).replace("\u093C", "").toLowerCase(Locale.ROOT);
    }

    static boolean hasPhoneNumber(String text) {
        return PHONE.matcher(text).find();
    }
}
