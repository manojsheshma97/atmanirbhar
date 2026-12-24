"use client";
import { useState } from "react";
import { useApp } from "@/components/AppProvider";
import { ListingCard } from "@/components/ListingCard";
import { RejectForm } from "@/components/RejectForm";
import { NeedsAccount } from "@/components/SignIn";
import { FormError, Loading, Problem } from "@/components/ui";
import { api, errorCode, useApi, type Listing } from "@/lib/api";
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
  const { data, error, reload } = useApi<Listing[]>("/admin/listings");
  const [problem, setProblem] = useState<string | null>(null);
  if (error) return <Problem code={error} onRetry={error === "offline" ? reload : undefined} />;
  if (!data) return <Loading />;
  if (data.length === 0) return <div className="empty"><h2>{t("nothingToReview")}</h2></div>;

  async function approve(id: string) {
    setProblem(null);
    try {
      await api(`/admin/listings/${id}/approve`, { method: "POST" });
    } catch (failure) {
      setProblem(errorCode(failure));
    }
    reload();
  }

  return (
    <>
      <FormError code={problem} />
      <ul className="stack">
        {data.map((listing) => (
          <ListingCard key={listing.id} listing={listing}>
            <p className="description" lang={languageOf(listing.description)}>{listing.description}</p>
            <p className="muted small-text full">{t("postedBy")}: {listing.ownerName}</p>
            <button className="button small" onClick={() => approve(listing.id)}>{t("approve")}</button>
            <RejectForm id={listing.id} label="reject" onDone={reload} />
          </ListingCard>
        ))}
      </ul>
    </>
  );
}
