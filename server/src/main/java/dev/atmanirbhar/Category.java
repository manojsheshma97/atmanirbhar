package dev.atmanirbhar;

import java.util.Set;

/** Keywords are single words, lower case, singular. They let a Hindi search find an English listing and the reverse. */
public enum Category {
    TAILORING("Tailoring", "सिलाई", "tailor", "stitching", "sewing", "silai", "darzi", "दर्जी", "blouse", "ब्लाउज"),
    CLEANING("Cleaning", "सफाई", "cleaner", "safai", "housekeeping", "maid", "झाड़ू", "पोछा"),
    COOKING("Food and cooking", "खाना", "cook", "food", "khana", "chef", "tiffin", "टिफिन", "रसोइया", "अचार", "pickle", "achar"),
    CONSTRUCTION("Building work", "निर्माण", "construction", "mason", "mistri", "मिस्त्री", "राजमिस्त्री", "मजदूर", "labour", "mazdoor", "painter", "पेंटर"),
    DRIVING("Driving", "ड्राइविंग", "driver", "ड्राइवर", "चालक", "taxi", "टैक्सी", "auto", "ऑटो"),
    DELIVERY("Delivery", "डिलीवरी", "courier", "कूरियर"),
    FARMING("Farming", "खेती", "farm", "farmer", "kheti", "kisan", "किसान", "vegetable", "सब्जी", "dairy", "डेयरी"),
    HANDICRAFT("Handicraft", "हस्तशिल्प", "craft", "handmade", "pottery", "मिट्टी", "बर्तन", "embroidery", "कढ़ाई", "basket", "टोकरी"),
    BEAUTY("Beauty", "ब्यूटी", "salon", "parlour", "पार्लर", "mehndi", "मेहंदी", "नाई", "barber"),
    REPAIR("Repair", "मरम्मत", "electrician", "इलेक्ट्रीशियन", "बिजली", "plumber", "प्लंबर", "mechanic", "मैकेनिक", "carpenter", "बढ़ई"),
    CARE("Child and elder care", "देखभाल", "nanny", "nurse", "नर्स", "caretaker", "आया", "babysitter"),
    SECURITY("Security", "सुरक्षा", "guard", "गार्ड", "watchman", "चौकीदार"),
    OTHER("Other", "अन्य");

    final String en;
    final String hi;
    private final Set<String> words;

    Category(String en, String hi, String... keywords) {
        this.en = en;
        this.hi = hi;
        this.words = SearchWords.vocabulary(en, hi, keywords);
    }

    boolean matches(String word) {
        return words.contains(word);
    }
}
