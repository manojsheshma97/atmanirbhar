import type { Metadata, Viewport } from "next";
import { cookies, headers } from "next/headers";
import type { ReactNode } from "react";
import { AppProvider } from "@/components/AppProvider";
import { Shell } from "@/components/Shell";
import type { Lang } from "@/lib/words";
import "./globals.css";

export const metadata: Metadata = {
  title: "Atmanirbhar | आत्मनिर्भर",
  description: "Find local work and sell your skills, in Hindi and English.",
};

export const viewport: Viewport = {
  viewportFit: "cover",
  themeColor: [
    { media: "(prefers-color-scheme: light)", color: "#f5f5f7" },
    { media: "(prefers-color-scheme: dark)", color: "#000000" },
  ],
};

export default async function Layout({ children }: { children: ReactNode }) {
  const saved = (await cookies()).get("lang")?.value;
  const preferred = (await headers()).get("accept-language")?.toLowerCase().startsWith("hi") ? "hi" : "en";
  const lang: Lang = saved === "hi" || saved === "en" ? saved : preferred;
  return (
    <html lang={lang}>
      <body>
        <AppProvider initialLang={lang}>
          <Shell>{children}</Shell>
        </AppProvider>
      </body>
    </html>
  );
}
