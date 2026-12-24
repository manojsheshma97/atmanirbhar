"use client";
import { useParams } from "next/navigation";
import { useApp } from "@/components/AppProvider";
import { ListingForm } from "@/components/ListingForm";
import { NeedsAccount } from "@/components/SignIn";
import { Loading, Problem } from "@/components/ui";
import { useApi, type Listing } from "@/lib/api";

export default function EditPage() {
  const { t } = useApp();
  return (
    <div className="narrow">
      <h1>{t("editTitle")}</h1>
      <p className="notice">{t("editHint")}</p>
      <NeedsAccount><Edit /></NeedsAccount>
    </div>
  );
}

function Edit() {
  const { id } = useParams<{ id: string }>();
  const { data, error, reload } = useApi<{ listing: Listing; mine: boolean }>(`/listings/${encodeURIComponent(id)}`);
  if (error) return <Problem code={error} onRetry={error === "offline" ? reload : undefined} />;
  if (!data) return <Loading />;
  if (!data.mine || data.listing.status === "CLOSED") return <Problem code="not_found" />;
  return <ListingForm existing={data.listing} />;
}
