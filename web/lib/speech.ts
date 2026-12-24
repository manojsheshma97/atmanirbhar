import type { Lang } from "./words.ts";

/** A listing can mix languages, so each part is read in the language it is written in. */
export const languageOf = (text: string): Lang => (/[\u0900-\u097F]/.test(text) ? "hi" : "en");

/** Neighbouring parts in the same language are joined, so the voice does not pause and restart. */
export function byLanguage(parts: string[]): { lang: Lang; text: string }[] {
  const groups: { lang: Lang; text: string }[] = [];
  for (const part of parts.map((p) => p.trim()).filter(Boolean)) {
    const lang = languageOf(part);
    const last = groups.at(-1);
    if (last?.lang === lang) last.text += `. ${part}`;
    else groups.push({ lang, text: part });
  }
  return groups;
}
