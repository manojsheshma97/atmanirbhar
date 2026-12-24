"use client";
import { useId, useState, type FormEvent } from "react";
import { api, errorCode, type Listing } from "@/lib/api";
import { useApp } from "./AppProvider";
import { FormError } from "./ui";

export function RejectForm({ listing, label, onDone }: { listing: Listing; label: "reject" | "takeDown"; onDone: () => void }) {
  const { t } = useApp();
  const field = useId();
  const [open, setOpen] = useState(false);
  const [reason, setReason] = useState("");
  const [problem, setProblem] = useState<string | null>(null);

  async function submit(event: FormEvent) {
    event.preventDefault();
    try {
      await api(`/admin/listings/${listing.id}/reject`, { method: "POST", body: { version: listing.version, reason } });
      setOpen(false);
      onDone();
    } catch (error) {
      setProblem(errorCode(error));
    }
  }

  if (!open) return <button type="button" className="button danger" onClick={() => setOpen(true)}>{t(label)}</button>;
  return (
    <form className="form reject" onSubmit={submit}>
      <div className="field">
        <label htmlFor={field}>{t("whyReject")}</label>
        <input id={field} autoFocus required maxLength={200} value={reason} onChange={(e) => setReason(e.target.value)} />
      </div>
      <FormError code={problem} />
      <button className="button danger" disabled={!reason.trim()}>{t(label)}</button>
    </form>
  );
}
