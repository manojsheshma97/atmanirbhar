"use client";
import { usePathname, useRouter, useSearchParams } from "next/navigation";
import { useState } from "react";
import { api, errorCode, useApi, type Listing } from "@/lib/api";
import type { Word } from "@/lib/words";
import { useApp } from "./AppProvider";
import { ListingCard } from "./ListingCard";
import { SearchBar } from "./SearchBar";
import { CategoryIcon, Chips, Loading, Problem } from "./ui";

type Page = { items: Listing[]; more: boolean };

/** Filters live in the address, so Back works and a search can be shared. */
export function Browse({ title, selling }: { title: Word; selling?: boolean }) {
  const { t, options, lang } = useApp();
  const router = useRouter();
  const path = usePathname();
  const params = useSearchParams();
  const q = params.get("q") ?? "";
  const category = params.get("category") ?? "";
  const city = params.get("city") ?? "";

  function change(name: string, value: string) {
    const next = new URLSearchParams(params);
    if (value) next.set(name, value);
    else next.delete(name);
    router.push(`${path}?${next}`, { scroll: false });
  }

  const query = new URLSearchParams({ q });
  if (selling !== undefined) query.set("selling", String(selling));
  if (category) query.set("category", category);
  if (city) query.set("city", city);

  return (
    <>
      <h1>{t(title)}</h1>
      <SearchBar key={q} initial={q} onSearch={(text) => change("q", text)} />
      <div className="filters">
        <Chips label={t("category")} value={category} onChange={(value) => change("category", value)}
          items={[{ value: "", text: t("all") }, ...options.categories.map((c) => ({ value: c.code, text: c[lang], icon: <CategoryIcon code={c.code} /> }))]} />
        <label className="inline-field">
          <span>{t("city")}</span>
          <select value={city} onChange={(event) => change("city", event.target.value)}>
            <option value="">{t("allCities")}</option>
            {options.cities.map((c) => <option key={c.code} value={c.code}>{c[lang]}</option>)}
          </select>
        </label>
      </div>
      <Results key={query.toString()} query={query.toString()} />
    </>
  );
}

export function Results({ query }: { query: string }) {
  const { t } = useApp();
  const first = useApi<Page>(`/listings?${query}`);
  const [extra, setExtra] = useState<Page[]>([]);
  const [problem, setProblem] = useState<string | null>(null);
  const [busy, setBusy] = useState(false);

  if (first.error) return <Problem code={first.error} onRetry={first.reload} />;
  if (!first.data) return <Loading />;
  const pages = [first.data, ...extra];
  // A new listing can push an old one onto the next page, so skip repeats.
  const items = [...new Map(pages.flatMap((page) => page.items).map((item) => [item.id, item])).values()];
  if (items.length === 0) {
    return <div className="empty"><h2>{t("nothingFound")}</h2><p>{t("nothingFoundHint")}</p></div>;
  }

  async function loadMore() {
    setBusy(true);
    setProblem(null);
    try {
      const page = await api<Page>(`/listings?${query}&page=${pages.length}`);
      setExtra((before) => [...before, page]);
    } catch (error) {
      setProblem(errorCode(error));
    }
    setBusy(false);
  }

  return (
    <>
      <ul className="grid">{items.map((item) => <ListingCard key={item.id} listing={item} />)}</ul>
      {problem && <Problem code={problem} />}
      {pages.at(-1)!.more && <button className="button quiet wide" disabled={busy} onClick={loadMore}>{t("more")}</button>}
    </>
  );
}
