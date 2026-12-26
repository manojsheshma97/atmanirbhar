"""Compares ways to search the sample listings with spoken-style sentences. Start the server with a fresh sample database first.

Each sentence has the one or two sample listings a person would want. A way is right when it finds one of them and nothing unrelated.
Run: python3 docs/measure.py
"""
import json
import re
import urllib.parse
import urllib.request

API = "http://127.0.0.1:8085/api/listings?"
BAGS, PICKLE, PARCELS, BLOUSE, TAILOR, COOK = ("Handmade cotton bags", "घर का बना आम का अचार", "Delivery helper", "ब्लाउज और सूट की सिलाई",
                                             "Tailor for a small workshop", "रसोइया चाहिए")
ASKED = [
    ("मुझे जयपुर में सिलाई का काम चाहिए", {TAILOR}), ("जयपुर में दर्जी का काम", {TAILOR}), ("tailoring job in Jaipur", {TAILOR}),
    ("mujhe silai ka kaam chahiye", {TAILOR, BLOUSE}), ("I want stitching work", {TAILOR, BLOUSE}), ("सिलाई", {TAILOR, BLOUSE}),
    ("tailor in Lucknow", {BLOUSE}), ("लखनऊ में ब्लाउज की सिलाई", {BLOUSE}), ("blouse", {BLOUSE, TAILOR}),
    ("हैदराबाद में डिलीवरी का काम चाहिए", {PARCELS}), ("delivery job in Hyderabad", {PARCELS}), ("कूरियर का काम", {PARCELS}),
    ("courier work", {PARCELS}), ("दिल्ली में खाना बनाने का काम", {COOK}), ("cook job in Delhi", {COOK}), ("dilli mein khana", {COOK}),
    ("I need a cook", {COOK, PICKLE}), ("आम का अचार खरीदना है", {PICKLE}), ("buy mango pickle", {PICKLE}), ("achar Lucknow", {PICKLE}),
    ("handmade bags", {BAGS}), ("हाथ से बने बैग", {BAGS}), ("handicraft from Jaipur", {BAGS}), ("जयपुर में हस्तशिल्प", {BAGS})]


def listings(query=""):
    with urllib.request.urlopen(API + urllib.parse.urlencode({"q": query})) as reply:
        return json.load(reply)["items"]


everything = listings()
words = lambda text: set(re.findall(r"[^\W_]+(?:[\u0900-\u0903\u093a-\u094f]+[^\W_]*)*", text.lower()))
texts = {x["title"]: f'{x["title"]} {x["description"]} {x["locality"]} {x["category"]} {x["city"]}'.lower() for x in everything}
FILLER = words("""a an and any for i in me my near need new of the to want with work job find show looking buy sell mujhe mein me main ka ke ki ko
se chahiye kaam naukri hai aur paas मुझे मुझको मैं में का के की को से पर और है चाहिए काम नौकरी नई नया कोई खरीदना""")  # the app's own list
useful = lambda q: words(q) - FILLER
WAYS = {
    "The whole sentence": lambda q: {t for t, text in texts.items() if q.lower() in text},
    "Every word said": lambda q: {t for t, text in texts.items() if words(q) <= words(text)},
    "Every useful word": lambda q: {t for t, text in texts.items() if useful(q) <= words(text)},
    "This app": lambda q: {x["title"] for x in listings(q)},
}
print(len(everything), "listings,", len(ASKED), "sentences")
for name, find in WAYS.items():
    right = [q for q, wanted in ASKED if find(q) and find(q) <= wanted]
    print(f"{name:20} right {len(right)}   nothing found {sum(not find(q) for q, _ in ASKED)}")
    if name == "This app":
        for q, wanted in ASKED:
            if q not in right:
                print("   wrong:", q, find(q))
