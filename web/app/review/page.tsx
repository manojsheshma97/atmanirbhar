"use client";
import { useState, type ReactNode } from "react";
import { useApp } from "@/components/AppProvider";
import { ListingCard } from "@/components/ListingCard";
import { RejectForm } from "@/components/RejectForm";
import { NeedsAccount } from "@/components/SignIn";
import { FormError, Loading, Problem } from "@/components/ui";
import { api, errorCode, useApi, type ReviewItem, type ReviewQueue } from "@/lib/api";
import { languageOf } from "@/lib/speech";

export default function ReviewPage() {
  const { t } = useApp();
  return (
    <div className="narrow">
      <h1>{t("reviewTitle")}</h1>
      <p className="intro">{t("reviewHint")}</p>
      <NeedsAccount><Queue /></NeedsAccount>
    </div>
  );
}

function Queue() {
  const { t } = useApp();
  const { data, error, reload } = useApi<ReviewQueue>("/admin/listings");
  const [problem, setProblem] = useState<string | null>(null);
  if (error) return <Problem code={error} onRetry={error === "offline" ? reload : undefined} />;
  if (!data) return <Loading />;

  async function act(path: string, body?: unknown) {
    setProblem(null);
    try {
      await api(`/admin/listings/${path}`, { method: "POST", body });
    } catch (failure) {
      setProblem(errorCode(failure));
    }
    reload();
  }

  return (
    <>
      <FormError code={problem} />
      {data.pending.length + data.reported.length === 0 && <div className="empty"><h2>{t("nothingToReview")}</h2></div>}
      {data.reported.length > 0 && (
        <section>
          <h2>{t("reportedSection")}</h2>
          <ul className="stack">
            {data.reported.map((item) => (
              <Item key={item.listing.id} item={item} reject="takeDown" onDone={reload}>
                <button className="button quiet small" onClick={() => act(`${item.listing.id}/dismiss-reports`)}>{t("keepLive")}</button>
              </Item>
            ))}
          </ul>
        </section>
      )}
      {data.pending.length > 0 && (
        <section>
          <h2>{t("waitingSection")}</h2>
          <ul className="stack">
            {data.pending.map((item) => (
              <Item key={item.listing.id} item={item} reject="reject" onDone={reload}>
                <button className="button small" onClick={() => act(`${item.listing.id}/approve`, { version: item.listing.version })}>{t("approve")}</button>
              </Item>
            ))}
          </ul>
        </section>
      )}
    </>
  );
}

function Item({ item: { listing, reports }, reject, onDone, children }: {
  item: ReviewItem; reject: "reject" | "takeDown"; onDone: () => void; children: ReactNode;
}) {
  const { t } = useApp();
  return (
    <ListingCard listing={listing}>
      <p className="description" lang={languageOf(listing.description)}>{listing.description}</p>
      <p className="muted small-text full">{t("postedBy")}: {listing.ownerName}</p>
      {reports.length > 0 && (
        <p className="reject-reason">{t("reportCounts")}: {reports.map((r) => `${t(r.reason)} (${r.count})`).join(", ")}</p>
      )}
      {children}
      <RejectForm listing={listing} label={reject} onDone={onDone} />
    </ListingCard>
  );
}
