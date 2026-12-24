"use client";
import { BriefcaseBusiness, ChevronRight, HandCoins, ShoppingBag } from "lucide-react";
import Link from "next/link";
import { useRouter } from "next/navigation";
import { useApp } from "@/components/AppProvider";
import { Results } from "@/components/Browse";
import { SearchBar } from "@/components/SearchBar";

export default function Home() {
  const { t } = useApp();
  const router = useRouter();
  const choices = [
    { href: "/jobs", title: "findWork", hint: "findWorkHint", Icon: BriefcaseBusiness },
    { href: "/shop", title: "buyLocal", hint: "buyLocalHint", Icon: ShoppingBag },
    { href: "/post", title: "sellOrHire", hint: "sellOrHireHint", Icon: HandCoins },
  ] as const;
  return (
    <>
      <h1>{t("homeTitle")}</h1>
      <p className="intro">{t("homeIntro")}</p>
      <SearchBar onSearch={(q) => router.push(`/search?${new URLSearchParams({ q })}`)} />
      <ul className="choices">
        {choices.map(({ href, title, hint, Icon }) => (
          <li key={href}>
            <Link href={href} className="card choice">
              <span className="choice-icon"><Icon aria-hidden /></span>
              <span><strong>{t(title)}</strong><span className="muted">{t(hint)}</span></span>
              <ChevronRight aria-hidden className="chevron" />
            </Link>
          </li>
        ))}
      </ul>
      <h2>{t("newest")}</h2>
      <Results query="q=" />
    </>
  );
}
