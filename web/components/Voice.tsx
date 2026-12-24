"use client";
import { Mic, Square, Volume2 } from "lucide-react";
import { useEffect, useRef, useState, useSyncExternalStore } from "react";
import { byLanguage } from "@/lib/speech";
import { useApp } from "./AppProvider";

type Recognition = {
  lang: string;
  start(): void;
  abort(): void;
  onresult: ((event: { results: { transcript: string }[][] }) => void) | null;
  onerror: ((event: { error: string }) => void) | null;
  onend: (() => void) | null;
};
type SpeechWindow = { SpeechRecognition?: new () => Recognition; webkitSpeechRecognition?: new () => Recognition };

const never = () => () => {};
const canListen = () => {
  const w = window as unknown as SpeechWindow;
  return Boolean(w.SpeechRecognition ?? w.webkitSpeechRecognition);
};
const canSpeak = () => "speechSynthesis" in window;

/** Turns speech into text. Hidden in browsers that cannot do it, where typing still works. */
export function MicButton({ label, big, onText }: { label: string; big?: boolean; onText: (text: string) => void }) {
  const { lang, t } = useApp();
  const supported = useSyncExternalStore(never, canListen, () => false);
  const [state, setState] = useState<"idle" | "listening" | "failed" | "blocked">("idle");
  const active = useRef<Recognition | null>(null);
  useEffect(() => () => active.current?.abort(), []);
  if (!supported) return null;

  function toggle() {
    if (active.current) {
      active.current.abort();
      return;
    }
    const w = window as unknown as SpeechWindow;
    const recognition = new (w.SpeechRecognition ?? w.webkitSpeechRecognition)!();
    recognition.lang = `${lang}-IN`;
    let outcome: "idle" | "failed" | "blocked" = "failed";
    recognition.onresult = (event) => {
      const text = event.results[0]?.[0]?.transcript.trim();
      if (!text) return;
      outcome = "idle";
      onText(text);
    };
    recognition.onerror = ({ error }) => {
      outcome = error === "aborted" ? "idle" : error === "not-allowed" || error === "service-not-allowed" ? "blocked" : "failed";
    };
    recognition.onend = () => {
      active.current = null;
      setState(outcome);
    };
    active.current = recognition;
    window.speechSynthesis?.cancel();
    recognition.start();
    setState("listening");
  }

  const note = state === "listening" ? t("listening") : state === "failed" ? t("voiceFailed") : state === "blocked" ? t("voiceBlocked") : "";
  return (
    <>
      <button type="button" className={`mic ${big ? "big" : ""}`} aria-label={label} aria-pressed={state === "listening"} onClick={toggle}>
        <Mic aria-hidden />
      </button>
      <span className="voice-note" role="status">{note}</span>
    </>
  );
}

/** Reads text aloud for people who find reading hard. */
export function ListenButton({ parts, name }: { parts: string[]; name: string }) {
  const { t } = useApp();
  const supported = useSyncExternalStore(never, canSpeak, () => false);
  const [speaking, setSpeaking] = useState(false);
  const [missing, setMissing] = useState(false);
  const mine = useRef(false);
  useEffect(() => () => {
    if (mine.current) window.speechSynthesis.cancel();
  }, []);
  if (!supported) return null;

  function toggle() {
    const synth = window.speechSynthesis;
    synth.cancel(); // also ends any other card that is being read
    if (speaking) {
      setSpeaking(false);
      mine.current = false;
      return;
    }
    const voices = synth.getVoices();
    const groups = byLanguage(parts);
    const voiceFor = (lang: string) =>
      voices.find((v) => v.lang.replace("_", "-") === `${lang}-IN`) ?? voices.find((v) => v.lang.startsWith(lang));
    const unavailable = voices.length > 0 && groups.some((g) => !voiceFor(g.lang));
    setMissing(unavailable);
    if (unavailable || groups.length === 0) return;
    const done = () => {
      mine.current = false;
      setSpeaking(false);
    };
    groups.forEach((group, index) => {
      const speech = new SpeechSynthesisUtterance(group.text);
      speech.lang = `${group.lang}-IN`;
      speech.voice = voiceFor(group.lang) ?? null;
      speech.rate = 0.9;
      if (index === groups.length - 1) speech.onend = done;
      speech.onerror = done;
      synth.speak(speech);
    });
    mine.current = true;
    setSpeaking(true);
  }

  return (
    <span className="listen">
      <button type="button" className="button quiet small" aria-label={`${speaking ? t("stopListening") : t("listen")}: ${name}`} onClick={toggle}>
        {speaking ? <Square aria-hidden /> : <Volume2 aria-hidden />}
        {speaking ? t("stopListening") : t("listen")}
      </button>
      <span className="voice-note" role="status">{missing ? t("noVoice") : ""}</span>
    </span>
  );
}
