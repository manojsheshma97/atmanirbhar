"use client";
import { Search } from "lucide-react";
import { useState } from "react";
import { useApp } from "./AppProvider";
import { MicButton } from "./Voice";

export function SearchBar({ initial = "", onSearch }: { initial?: string; onSearch: (query: string) => void }) {
  const { t } = useApp();
  const [text, setText] = useState(initial);
  return (
    <form
      className="search"
      role="search"
      onSubmit={(event) => {
        event.preventDefault();
        onSearch(text.trim());
      }}
    >
      <div className="search-field">
        <Search aria-hidden />
        <input type="search" enterKeyHint="search" maxLength={200} aria-label={t("search")} placeholder={t("searchPlaceholder")}
          value={text} onChange={(event) => setText(event.target.value)} />
        <button className="button small">{t("search")}</button>
      </div>
      <MicButton big label={t("speakSearch")} onText={(spoken) => {
        setText(spoken);
        onSearch(spoken);
      }} />
    </form>
  );
}
