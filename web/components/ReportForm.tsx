"use client";
import { Flag } from "lucide-react";
import { useState } from "react";
import { api, errorCode, REASONS, type Reason } from "@/lib/api";
import { useApp } from "./AppProvider";
import { NeedsAccount } from "./SignIn";
import { FormError } from "./ui";

export function ReportForm({ id }: { id: string }) {
  const { t } = useApp();
  const [open, setOpen] = useState(false);
  const [reason, setReason] = useState<Reason | null>(null);
  const [state, setState] = useState<"idle" | "busy" | "sent">("idle");
  const [problem, setProblem] = useState<string | null>(null);

  async function send() {
    setState("busy");
    setProblem(null);
    try {
      await api(`/listings/${id}/reports`, { method: "POST", body: { reason } });
      setState("sent");
    } catch (error) {
      setProblem(errorCode(error));
      setState("idle");
    }
  }

  if (state === "sent") return <p className="notice" role="status"><strong>{t("reported")}</strong> {t("reportedHint")}</p>;
  if (!open) {
    return <button className="button plain report-button" onClick={() => setOpen(true)}><Flag aria-hidden />{t("report")}</button>;
  }
  return (
    <NeedsAccount>
      <section className="card form" aria-labelledby="report-title">
        <h2 id="report-title">{t("reportTitle")}</h2>
        <div className="reasons" role="group" aria-labelledby="report-title">
          {REASONS.map((value) => (
            <button type="button" key={value} aria-pressed={reason === value} onClick={() => setReason(value)}>{t(value)}</button>
          ))}
        </div>
        <p className="muted small-text">{t("reportedHint")}</p>
        <FormError code={problem} />
        <button className="button wide" disabled={!reason || state === "busy"} onClick={send}>{t("sendReport")}</button>
        <button className="button plain wide" onClick={() => setOpen(false)}>{t("cancel")}</button>
      </section>
    </NeedsAccount>
  );
}
