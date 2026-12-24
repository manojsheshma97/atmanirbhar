"use client";
import { useApp } from "@/components/AppProvider";
import { ListingForm } from "@/components/ListingForm";
import { NeedsAccount } from "@/components/SignIn";

export default function PostPage() {
  const { t } = useApp();
  return (
    <div className="narrow">
      <h1>{t("postTitle")}</h1>
      <NeedsAccount><ListingForm /></NeedsAccount>
    </div>
  );
}
