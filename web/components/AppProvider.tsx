"use client";
import { createContext, useCallback, useContext, useEffect, useMemo, useState, type ReactNode } from "react";
import { api, useApi, type Me, type Option, type Options } from "@/lib/api";
import { say, sayError, type Lang, type Word } from "@/lib/words";

type App = {
  lang: Lang;
  setLang: (lang: Lang) => void;
  t: (word: Word) => string;
  tError: (code: string) => string;
  /** undefined while loading, null when signed out */
  me: Me | null | undefined;
  refreshMe: () => Promise<Me | null>;
  options: Options;
  label: (list: Option[], code: string) => string;
};

const Context = createContext<App | null>(null);

export function useApp(): App {
  const app = useContext(Context);
  if (!app) throw new Error("useApp needs AppProvider");
  return app;
}

const NO_OPTIONS: Options = { categories: [], cities: [] };

export function AppProvider({ initialLang, children }: { initialLang: Lang; children: ReactNode }) {
  const [lang, setLangState] = useState(initialLang);
  const [me, setMe] = useState<Me | null | undefined>(undefined);
  const { data: options = NO_OPTIONS } = useApi<Options>("/options");

  const refreshMe = useCallback(async () => {
    const next = await api<Me | null>("/me").catch(() => null);
    setMe(next);
    return next;
  }, []);
  useEffect(() => void refreshMe(), [refreshMe]);

  const app = useMemo<App>(
    () => ({
      lang,
      setLang: (next) => {
        document.cookie = `lang=${next}; path=/; max-age=31536000; samesite=lax`;
        document.documentElement.lang = next;
        window.speechSynthesis?.cancel();
        setLangState(next);
      },
      t: (word) => say(lang, word),
      tError: (code) => sayError(lang, code),
      me,
      refreshMe,
      options,
      label: (list, code) => list.find((o) => o.code === code)?.[lang] ?? "",
    }),
    [lang, me, refreshMe, options],
  );
  return <Context value={app}>{children}</Context>;
}
