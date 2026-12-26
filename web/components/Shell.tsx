"use client";
import { BriefcaseBusiness, CirclePlus, House, ShieldCheck, ShoppingBag, UserRound } from "lucide-react";
import Link from "next/link";
import { usePathname } from "next/navigation";
import type { ReactNode } from "react";
import { useApp } from "./AppProvider";

export function Shell({ children }: { children: ReactNode }) {
  const { lang, setLang, t, me } = useApp();
  const path = usePathname();
  const tabs = [
    { href: "/", word: "home", Icon: House },
    { href: "/jobs", word: "jobs", Icon: BriefcaseBusiness },
    { href: "/shop", word: "shop", Icon: ShoppingBag },
    { href: "/post", word: "post", Icon: CirclePlus },
    { href: "/me", word: "me", Icon: UserRound },
  ] as const;
  return (
    <>
      <header className="topbar">
        <Link href="/" className="brand">{t("appName")}</Link>
        <div className="topbar-actions">
          {me?.admin && (
            <Link href="/review" className="button quiet small"><ShieldCheck aria-hidden />{t("review")}</Link>
          )}
          <div className="segments" role="group" aria-label="भाषा / Language">
            <button lang="hi" aria-pressed={lang === "hi"} onClick={() => setLang("hi")}>हिन्दी</button>
            <button lang="en" aria-pressed={lang === "en"} onClick={() => setLang("en")}>English</button>
          </div>
        </div>
      </header>
      <nav className="tabs" aria-label={t("menu")}>
        {tabs.map(({ href, word, Icon }) => (
          <Link key={href} href={href} aria-current={path === href ? "page" : undefined}>
            <Icon aria-hidden />
            <span>{t(word)}</span>
          </Link>
        ))}
      </nav>
      <main>
        {children}
        {path === "/" && <p className="center"><a href="/developer.html" className="button plain small">{t("developer")}</a></p>}
      </main>
    </>
  );
}
