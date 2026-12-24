"use client";
import { BriefcaseBusiness, Camera, CircleCheck, HandHeart, ShoppingBag } from "lucide-react";
import Link from "next/link";
import { useState, type FormEvent } from "react";
import { useApp } from "@/components/AppProvider";
import { NeedsAccount } from "@/components/SignIn";
import { CategoryIcon, Chips, FormError } from "@/components/ui";
import { MicButton } from "@/components/Voice";
import { api, errorCode, type Kind, type Unit } from "@/lib/api";
import { shrink } from "@/lib/photo";

const KINDS = [
  { kind: "JOB", word: "postJob", Icon: BriefcaseBusiness },
  { kind: "PRODUCT", word: "postProduct", Icon: ShoppingBag },
  { kind: "SERVICE", word: "postService", Icon: HandHeart },
] as const;
const UNITS: Record<Kind, Unit[]> = {
  JOB: ["DAY", "MONTH", "HOUR"],
  PRODUCT: ["PIECE", "KG"],
  SERVICE: ["WORK", "PIECE", "HOUR", "DAY"],
};
const EMPTY = { title: "", description: "", category: "", city: "", locality: "", price: "" };

export default function PostPage() {
  const { t } = useApp();
  return (
    <div className="narrow">
      <h1>{t("postTitle")}</h1>
      <NeedsAccount><PostForm /></NeedsAccount>
    </div>
  );
}

function PostForm() {
  const { t, lang, options } = useApp();
  const [kind, setKind] = useState<Kind | null>(null);
  const [unit, setUnit] = useState<Unit>("DAY");
  const [form, setForm] = useState(EMPTY);
  const [photoId, setPhotoId] = useState<string | null>(null);
  const [state, setState] = useState<"idle" | "photo" | "busy" | "done">("idle");
  const [problem, setProblem] = useState<string | null>(null);
  const set = (name: keyof typeof EMPTY, value: string) => setForm((before) => ({ ...before, [name]: value }));
  const add = (name: "title" | "description" | "locality", limit: number) => (spoken: string) =>
    setForm((before) => ({ ...before, [name]: `${before[name]} ${spoken}`.trim().slice(0, limit) }));

  async function choosePhoto(file: File | undefined) {
    if (!file) return;
    setState("photo");
    setProblem(null);
    try {
      const body = new FormData();
      body.append("file", await shrink(file), "photo.jpg");
      setPhotoId((await api<{ id: string }>("/photos", { method: "POST", body })).id);
    } catch (error) {
      setProblem(errorCode(error) === "offline" && navigator.onLine ? "photo_invalid" : errorCode(error));
    }
    setState("idle");
  }

  async function submit(event: FormEvent) {
    event.preventDefault();
    setState("busy");
    setProblem(null);
    try {
      await api("/listings", { method: "POST", body: { ...form, kind, unit, price: Number(form.price), photoId } });
      setState("done");
    } catch (error) {
      setProblem(errorCode(error));
      setState("idle");
    }
  }

  if (state === "done") {
    return (
      <div className="card done" role="status">
        <CircleCheck aria-hidden />
        <h2>{t("posted")}</h2>
        <p>{t("postedHint")}</p>
        <Link className="button" href="/me">{t("seeMine")}</Link>
        <button className="button plain" onClick={() => {
          setForm(EMPTY);
          setPhotoId(null);
          setKind(null);
          setState("idle");
        }}>{t("postAnother")}</button>
      </div>
    );
  }

  return (
    <form className="form" onSubmit={submit}>
      <div className="kinds" role="group" aria-label={t("postTitle")}>
        {KINDS.map(({ kind: value, word, Icon }) => (
          <button type="button" key={value} className="card" aria-pressed={kind === value} onClick={() => {
            setKind(value);
            setUnit(UNITS[value][0]);
          }}>
            <Icon aria-hidden />{t(word)}
          </button>
        ))}
      </div>
      {kind && (
        <div className="card form">
          <div className="field">
            <span id="category">{t("category")} </span>
            <Chips label={t("category")} value={form.category} onChange={(value) => set("category", value)}
              items={options.categories.map((c) => ({ value: c.code, text: c[lang], icon: <CategoryIcon code={c.code} /> }))} />
          </div>
          <div className="field">
            <label htmlFor="title">{t("title")}</label>
            <div className="with-mic">
              <input id="title" required maxLength={80} placeholder={t("titleHint")} value={form.title} onChange={(e) => set("title", e.target.value)} />
              <MicButton label={`${t("speakInstead")}: ${t("title")}`} onText={add("title", 80)} />
            </div>
          </div>
          <div className="field">
            <label htmlFor="description">{t("description")}</label>
            <div className="with-mic">
              <textarea id="description" required rows={4} maxLength={1000} placeholder={t("descriptionHint")} value={form.description}
                onChange={(e) => set("description", e.target.value)} />
              <MicButton label={`${t("speakInstead")}: ${t("description")}`} onText={add("description", 1000)} />
            </div>
            <small>{t("noPhoneHint")}</small>
          </div>
          <div className="field">
            <label htmlFor="price">{kind === "JOB" ? t("pay") : t("price")}</label>
            <input id="price" required inputMode="numeric" pattern="[0-9]{1,8}" maxLength={8} value={form.price}
              onChange={(e) => set("price", e.target.value.replace(/\D/g, ""))} />
            <Chips label={t("unit")} value={unit} onChange={setUnit} items={UNITS[kind].map((value) => ({ value, text: t(value) }))} />
          </div>
          <div className="field">
            <label htmlFor="city">{t("city")}</label>
            <select id="city" required value={form.city} onChange={(e) => set("city", e.target.value)}>
              <option value="" disabled></option>
              {options.cities.map((c) => <option key={c.code} value={c.code}>{c[lang]}</option>)}
            </select>
          </div>
          <div className="field">
            <label htmlFor="locality">{t("locality")}</label>
            <div className="with-mic">
              <input id="locality" maxLength={80} value={form.locality} onChange={(e) => set("locality", e.target.value)} />
              <MicButton label={`${t("speakInstead")}: ${t("locality")}`} onText={add("locality", 80)} />
            </div>
          </div>
          <div className="field">
            <span>{t("photo")}</span>
            {/* eslint-disable-next-line @next/next/no-img-element */}
            {photoId && <img className="photo-preview" src={`/api/photos/${photoId}`} alt={t("photo")} />}
            <label className="button quiet file-button">
              <Camera aria-hidden />{state === "photo" ? `${t("uploading")}…` : photoId ? t("changePhoto") : t("addPhoto")}
              <input type="file" accept="image/jpeg,image/png" disabled={state === "photo"} onChange={(e) => {
                void choosePhoto(e.target.files?.[0]);
                e.target.value = "";
              }} />
            </label>
          </div>
          <FormError code={problem} />
          <button className="button wide" disabled={state !== "idle" || !form.category}>{t("postIt")}</button>
        </div>
      )}
    </form>
  );
}
