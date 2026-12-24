"use client";
import { ChevronLeft, CircleCheck, MapPin, ShieldAlert } from "lucide-react";
import Link from "next/link";
import { useParams, useRouter } from "next/navigation";
import { useEffect, useState, type FormEvent } from "react";
import { useApp } from "@/components/AppProvider";
import { RejectForm } from "@/components/RejectForm";
import { ReportForm } from "@/components/ReportForm";
import { NeedsAccount } from "@/components/SignIn";
import { FormError, Loading, Picture, Problem, useListingText } from "@/components/ui";
import { ListenButton, MicButton } from "@/components/Voice";
import { api, errorCode, useApi, type Kind, type Listing } from "@/lib/api";
import { languageOf } from "@/lib/speech";

const ACTION = { JOB: "apply", PRODUCT: "askToBuy", SERVICE: "askToBook" } as const satisfies Record<Kind, string>;

export default function ListingPage() {
  const { id } = useParams<{ id: string }>();
  const { t, me } = useApp();
  const router = useRouter();
  const text = useListingText();
  const { data, error, reload } = useApi<{ listing: Listing; mine: boolean }>(`/listings/${encodeURIComponent(id)}`);
  // Signing in here can show that this is the person's own listing. Reloading keeps the open form in place.
  const phone = me?.phone;
  useEffect(() => {
    if (phone) reload();
  }, [phone, reload]);
  if (error) return <Problem code={error} onRetry={error === "offline" ? reload : undefined} />;
  if (!data) return <Loading />;
  const { listing, mine } = data;
  const { place, price, category, kind } = text(listing);

  return (
    <article className="detail">
      <button className="button plain back" onClick={() => (window.history.length > 1 ? router.back() : router.push("/"))}>
        <ChevronLeft aria-hidden />{t("back")}
      </button>
      <Picture listing={listing} />
      <p className="muted">{kind} · {category}</p>
      <h1 lang={languageOf(listing.title)}>{listing.title}</h1>
      <p className="price large">{price}</p>
      <p className="place"><MapPin aria-hidden />{place}</p>
      <ListenButton name={listing.title} parts={[kind, listing.title, price, place, listing.description]} />
      <p className="description" lang={languageOf(listing.description)}>{listing.description}</p>
      <p className="muted small-text">{t("postedBy")}: {listing.ownerName} · {t("postedOn")}: {listing.postedOn}</p>
      {listing.status !== "LIVE" && <p className="notice">{t(listing.status)}{listing.rejectReason && ` · ${listing.rejectReason}`}</p>}
      {mine ? <MyListing listing={listing} /> : listing.status === "LIVE" && <AskForm listing={listing} />}
      {!mine && listing.status === "LIVE" && <ReportForm id={listing.id} />}
      {me?.admin && listing.status === "LIVE" && (
        <RejectForm listing={listing} label="takeDown" onDone={reload} />
      )}
    </article>
  );
}

function MyListing({ listing }: { listing: Listing }) {
  const { t } = useApp();
  return (
    <>
      <p className="notice">{t("yourListing")}</p>
      {listing.status !== "CLOSED" && <Link className="button quiet" href={`/edit/${listing.id}`}>{t("edit")}</Link>}
    </>
  );
}

function AskForm({ listing }: { listing: Listing }) {
  const { t } = useApp();
  const [open, setOpen] = useState(false);
  const [message, setMessage] = useState("");
  const [state, setState] = useState<"idle" | "busy" | "sent">("idle");
  const [problem, setProblem] = useState<string | null>(null);

  async function send(event: FormEvent) {
    event.preventDefault();
    setState("busy");
    setProblem(null);
    try {
      await api(`/listings/${listing.id}/requests`, { method: "POST", body: { message } });
      setState("sent");
    } catch (error) {
      setProblem(errorCode(error));
      setState("idle");
    }
  }

  if (state === "sent") {
    return (
      <div className="card done" role="status">
        <CircleCheck aria-hidden />
        <h2>{t("sent")}</h2>
        <p>{t("sentHint")}</p>
        <Link className="button quiet" href="/me">{t("seeMyRequests")}</Link>
      </div>
    );
  }
  return (
    <>
      <p className="safety"><ShieldAlert aria-hidden />{t("staySafe")}</p>
      {!open ? (
        <button className="button wide" onClick={() => setOpen(true)}>{t(ACTION[listing.kind])}</button>
      ) : (
        <NeedsAccount>
          <form className="card form" onSubmit={send}>
            <div className="field">
              <label htmlFor="message">{t("messageOptional")}</label>
              <div className="with-mic">
                <textarea id="message" rows={3} maxLength={500} value={message} onChange={(e) => setMessage(e.target.value)} />
                <MicButton label={t("speakInstead")} onText={(spoken) => setMessage((before) => `${before} ${spoken}`.trim())} />
              </div>
              <small>{t("sentHint")}</small>
            </div>
            <FormError code={problem} />
            <button className="button wide" disabled={state === "busy"}>{t("send")}</button>
          </form>
        </NeedsAccount>
      )}
    </>
  );
}
