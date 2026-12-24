"use client";
import { useState, type FormEvent, type ReactNode } from "react";
import { api, errorCode } from "@/lib/api";
import { useApp } from "./AppProvider";
import { FormError, Loading } from "./ui";

/** Shows its contents only to someone who is signed in and has a name. */
export function NeedsAccount({ children }: { children: ReactNode }) {
  const { me } = useApp();
  if (me === undefined) return <Loading />;
  return me?.name ? children : <SignIn />;
}

function SignIn() {
  const { t, me, refreshMe } = useApp();
  const [step, setStep] = useState<"phone" | "code">("phone");
  const [phone, setPhone] = useState("");
  const [code, setCode] = useState("");
  const [name, setName] = useState("");
  const [testCode, setTestCode] = useState("");
  const [problem, setProblem] = useState<string | null>(null);
  const [busy, setBusy] = useState(false);

  function submit(action: () => Promise<unknown>) {
    return async (event: FormEvent) => {
      event.preventDefault();
      setBusy(true);
      setProblem(null);
      try {
        await action();
      } catch (error) {
        setProblem(errorCode(error));
      }
      setBusy(false);
    };
  }

  if (me) {
    return (
      <form className="card form" onSubmit={submit(async () => {
        await api("/me", { method: "PUT", body: { name } });
        await refreshMe();
      })}>
        <label className="field">
          <span>{t("yourName")}</span>
          <input autoFocus required maxLength={60} autoComplete="name" value={name} onChange={(e) => setName(e.target.value)} />
          <small>{t("nameHint")}</small>
        </label>
        <FormError code={problem} />
        <button className="button wide" disabled={busy || !name.trim()}>{t("save")}</button>
      </form>
    );
  }

  if (step === "code") {
    return (
      <form className="card form" onSubmit={submit(async () => {
        await api("/sign-in", { method: "POST", body: { phone, code } });
        await refreshMe();
      })}>
        <p className="notice">{t("testCode")} <strong className="test-code">{testCode}</strong></p>
        <label className="field">
          <span>{t("code")}</span>
          <input autoFocus required inputMode="numeric" autoComplete="one-time-code" pattern="[0-9]{6}" maxLength={6}
            value={code} onChange={(e) => setCode(e.target.value.replace(/\D/g, ""))} />
        </label>
        <FormError code={problem} />
        <button className="button wide" disabled={busy || code.length !== 6}>{t("signIn")}</button>
        <button type="button" className="button plain wide" onClick={() => {
          setStep("phone");
          setCode("");
          setProblem(null);
        }}>{t("changeNumber")}</button>
      </form>
    );
  }

  return (
    <form className="card form" onSubmit={submit(async () => {
      const sent = await api<{ testCode: string }>("/sign-in/code", { method: "POST", body: { phone } });
      setTestCode(sent.testCode);
      setStep("code");
    })}>
      <div>
        <h2>{t("signIn")}</h2>
        <p className="muted">{t("signInHint")}</p>
      </div>
      <label className="field">
        <span>{t("phone")}</span>
        <input required type="tel" autoComplete="tel" maxLength={20} value={phone} onChange={(e) => setPhone(e.target.value)} />
      </label>
      <FormError code={problem} />
      <button className="button wide" disabled={busy || !phone.trim()}>{t("getCode")}</button>
    </form>
  );
}
