"use client";
import { Phone } from "lucide-react";
import Link from "next/link";
import { useState } from "react";
import { useApp } from "@/components/AppProvider";
import { ListingCard } from "@/components/ListingCard";
import { NeedsAccount } from "@/components/SignIn";
import { FormError, Loading, Problem } from "@/components/ui";
import { ListenButton } from "@/components/Voice";
import { api, errorCode, useApi, type Activity } from "@/lib/api";
import { languageOf } from "@/lib/speech";

export default function MePage() {
  const { t, me } = useApp();
  return (
    <div className="narrow">
      <h1>{me?.name ? `${t("hello")}, ${me.name}` : t("me")}</h1>
      <NeedsAccount><MyActivity /></NeedsAccount>
    </div>
  );
}

function MyActivity() {
  const { t, refreshMe } = useApp();
  const { data, error, reload } = useApi<Activity>("/me/activity");
  const [problem, setProblem] = useState<string | null>(null);

  async function act(path: string) {
    setProblem(null);
    try {
      await api(path, { method: "POST" });
    } catch (failure) {
      setProblem(errorCode(failure));
    }
    reload();
  }

  if (error) return <Problem code={error} onRetry={reload} />;
  if (!data) return <Loading />;
  const titleOf = (id: string) => data.listings.find((l) => l.id === id)?.title ?? "";

  return (
    <>
      <FormError code={problem} />
      <section>
        <h2>{t("received")}</h2>
        {data.received.length === 0 && <p className="muted">{t("noneReceived")}</p>}
        <ul className="stack">
          {data.received.map((r) => (
            <li key={r.id} className="card person">
              <p className="muted small-text">{titleOf(r.listingId)}</p>
              <p className="listing-title">{r.name}</p>
              {r.message && <p lang={languageOf(r.message)}>{r.message}</p>}
              {r.status !== "SENT" && <p className="muted">{t(r.status)}</p>}
              <div className="listing-actions">
                <ListenButton name={r.name} parts={[r.name, titleOf(r.listingId), r.message]} />
                {r.status === "SENT" && <>
                  <button className="button small" onClick={() => act(`/requests/${r.id}/accept`)}>{t("accept")}</button>
                  <button className="button quiet small" onClick={() => act(`/requests/${r.id}/decline`)}>{t("decline")}</button>
                </>}
                {r.phone && <Call phone={r.phone} />}
              </div>
            </li>
          ))}
        </ul>
      </section>
      <section>
        <h2>{t("myRequests")}</h2>
        {data.sent.length === 0 && <p className="muted">{t("noneRequests")}</p>}
        <ul className="stack">
          {data.sent.map((r) => (
            <li key={r.id} className="card person">
              <p className="muted small-text">{t(r.kind)} · {r.name}</p>
              <p className="listing-title" lang={languageOf(r.title)}>{r.title}</p>
              <p className="muted">{t(r.status)}</p>
              {r.phone && <div className="listing-actions"><Call phone={r.phone} /></div>}
            </li>
          ))}
        </ul>
      </section>
      <section>
        <h2>{t("myListings")}</h2>
        {data.listings.length === 0 && <p className="muted">{t("noneListings")} <Link href="/post">{t("postIt")}</Link></p>}
        <ul className="stack">
          {data.listings.map((listing) => (
            <ListingCard key={listing.id} listing={listing}>
              <span className="badge">{t(listing.status)}</span>
              {listing.status !== "CLOSED" && <Link className="button quiet small" href={`/edit/${listing.id}`}>{t("edit")}</Link>}
              {(listing.status === "LIVE" || listing.status === "PENDING") && (
                <button className="button quiet small" onClick={() => window.confirm(t("confirmClose")) && act(`/listings/${listing.id}/close`)}>
                  {t("close")}
                </button>
              )}
              {listing.rejectReason && <p className="reject-reason">{t("reason")}: {listing.rejectReason}</p>}
            </ListingCard>
          ))}
        </ul>
      </section>
      <button className="button plain wide" onClick={async () => {
        await api("/sign-out", { method: "POST" }).catch(() => null);
        await refreshMe();
      }}>{t("signOut")}</button>
      <DeleteAccount />
    </>
  );
}

function DeleteAccount() {
  const { t, refreshMe } = useApp();
  const [open, setOpen] = useState(false);
  const [busy, setBusy] = useState(false);
  const [problem, setProblem] = useState<string | null>(null);

  async function remove() {
    setBusy(true);
    setProblem(null);
    try {
      await api("/me", { method: "DELETE" });
      await refreshMe(); // signed out now, so this page shows sign-in
    } catch (error) {
      setProblem(errorCode(error));
      setBusy(false);
    }
  }

  if (!open) return <button className="button plain wide delete-link" onClick={() => setOpen(true)}>{t("deleteAccount")}</button>;
  return (
    <section className="card form" role="alertdialog" aria-labelledby="delete-title" aria-describedby="delete-hint">
      <h2 id="delete-title">{t("deleteTitle")}</h2>
      <p id="delete-hint">{t("deleteHint")}</p>
      <ListenButton name={t("deleteTitle")} parts={[t("deleteTitle"), t("deleteHint")]} />
      <FormError code={problem} />
      <button autoFocus className="button quiet wide" onClick={() => setOpen(false)}>{t("cancel")}</button>
      <button className="button danger wide" disabled={busy} onClick={remove}>{t("deleteYes")}</button>
    </section>
  );
}

function Call({ phone }: { phone: string }) {
  const { t } = useApp();
  return <a className="button small" href={`tel:+91${phone}`}><Phone aria-hidden />{t("call")} {phone}</a>;
}
