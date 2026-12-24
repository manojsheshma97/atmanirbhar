package dev.atmanirbhar;

import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/** Picks the useful words out of a spoken sentence, such as "मुझे जयपुर में सिलाई का काम चाहिए". */
final class SearchWords {
    private static final int MAX_WORDS = 8;
    private static final Set<String> FILLER = Stream.of("""
            a an and any for i in me my near need new of the to want with work job find show looking buy sell
            mujhe mein me main ka ke ki ko se chahiye kaam naukri hai aur paas
            मुझे मुझको मैं में का के की को से पर और है हैं हूं हूँ चाहिए काम नौकरी जॉब रोजगार पास नई नया कोई दिखाओ खोजो ढूंढो खरीदना बेचना वाला वाली वाले
            """.trim().split("\\s+")).map(Text::forSearch).collect(Collectors.toUnmodifiableSet());

    private SearchWords() {
    }

    static List<String> from(String query) {
        return split(query).filter(word -> !FILLER.contains(word)).distinct().limit(MAX_WORDS).toList();
    }

    static Set<String> vocabulary(String en, String hi, String... more) {
        Set<String> words = Stream.concat(Stream.of(en, hi), Arrays.stream(more))
                .flatMap(SearchWords::split).collect(Collectors.toCollection(HashSet::new));
        words.removeAll(FILLER);
        return Set.copyOf(words);
    }

    private static Stream<String> split(String text) {
        return Arrays.stream(Text.forSearch(text).split("[^\\p{L}\\p{M}\\p{N}]+"))
                .filter(word -> !word.isEmpty()).map(SearchWords::singular);
    }

    /** Enough for "drivers" to match "driver". Hindi words are left alone. */
    private static String singular(String word) {
        return word.length() > 3 && word.endsWith("s") ? word.substring(0, word.length() - 1) : word;
    }
}
