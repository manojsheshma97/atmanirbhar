package dev.atmanirbhar;

import java.util.Set;

public enum City {
    AHMEDABAD("Ahmedabad", "अहमदाबाद"),
    BENGALURU("Bengaluru", "बेंगलुरु", "bangalore", "बैंगलोर"),
    BHOPAL("Bhopal", "भोपाल"),
    CHENNAI("Chennai", "चेन्नई"),
    DELHI("Delhi", "दिल्ली", "dilli"),
    HYDERABAD("Hyderabad", "हैदराबाद"),
    INDORE("Indore", "इंदौर"),
    JAIPUR("Jaipur", "जयपुर"),
    JODHPUR("Jodhpur", "जोधपुर"),
    KANPUR("Kanpur", "कानपुर"),
    KOLKATA("Kolkata", "कोलकाता", "calcutta"),
    LUCKNOW("Lucknow", "लखनऊ"),
    MUMBAI("Mumbai", "मुंबई", "bombay"),
    PATNA("Patna", "पटना"),
    PUNE("Pune", "पुणे"),
    RANCHI("Ranchi", "रांची"),
    UDAIPUR("Udaipur", "उदयपुर"),
    VARANASI("Varanasi", "वाराणसी", "banaras", "बनारस");

    final String en;
    final String hi;
    private final Set<String> words;

    City(String en, String hi, String... otherNames) {
        this.en = en;
        this.hi = hi;
        this.words = SearchWords.vocabulary(en, hi, otherNames);
    }

    boolean matches(String word) {
        return words.contains(word);
    }
}
