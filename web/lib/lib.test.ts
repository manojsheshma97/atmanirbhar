import assert from "node:assert/strict";
import { test } from "node:test";
import { byLanguage } from "./speech.ts";
import { rupees, say, sayError } from "./words.ts";

test("mixed text is read in the right languages", () => {
  assert.deepEqual(byLanguage(["Tailor needed", " ", "₹500", "जयपुर", "सिलाई"]), [
    { lang: "en", text: "Tailor needed. ₹500" },
    { lang: "hi", text: "जयपुर. सिलाई" },
  ]);
});

test("words, errors and prices", () => {
  assert.equal(say("hi", "jobs"), "काम");
  assert.equal(say("en", "jobs"), "Jobs");
  assert.equal(sayError("en", "something new"), sayError("en", "offline"));
  assert.equal(rupees(1250000), "₹12,50,000");
});
