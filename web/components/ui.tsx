"use client";
import {
  Baby, Brush, Car, Ellipsis, Hammer, HardHat, Package, Palette, Scissors, Shield, Sprout, UtensilsCrossed, WandSparkles,
  type LucideIcon,
} from "lucide-react";
import type { ReactNode } from "react";
import type { Listing } from "@/lib/api";
import { rupees } from "@/lib/words";
import { useApp } from "./AppProvider";

const ICONS: Record<string, LucideIcon> = {
  TAILORING: Scissors, CLEANING: Brush, COOKING: UtensilsCrossed, CONSTRUCTION: HardHat, DRIVING: Car, DELIVERY: Package,
  FARMING: Sprout, HANDICRAFT: Palette, BEAUTY: WandSparkles, REPAIR: Hammer, CARE: Baby, SECURITY: Shield,
};

export function CategoryIcon({ code }: { code: string }) {
  const Icon = ICONS[code] ?? Ellipsis;
  return <Icon aria-hidden />;
}

export function Picture({ listing }: { listing: Listing }) {
  return (
    <div className="picture">
      {listing.photoId ? (
        // eslint-disable-next-line @next/next/no-img-element -- private photos need the sign-in cookie
        <img src={`/api/photos/${listing.photoId}`} alt="" loading="lazy" />
      ) : (
        <CategoryIcon code={listing.category} />
      )}
    </div>
  );
}

export function useListingText() {
  const { t, options, label } = useApp();
  return (listing: Listing) => {
    const place = [listing.locality, label(options.cities, listing.city)].filter(Boolean).join(", ");
    const price = `${rupees(listing.price)} ${t(listing.unit)}`;
    return { place, price, category: label(options.categories, listing.category), kind: t(listing.kind) };
  };
}

export function Loading() {
  const { t } = useApp();
  return <p className="muted center" role="status">{t("loading")}…</p>;
}

export function Problem({ code, onRetry }: { code: string; onRetry?: () => void }) {
  const { t, tError } = useApp();
  return (
    <div className="empty" role="alert">
      <p>{tError(code)}</p>
      {onRetry && <button className="button quiet" onClick={onRetry}>{t("retry")}</button>}
    </div>
  );
}

export function FormError({ code }: { code: string | null }) {
  const { tError } = useApp();
  return <p className="form-error" role="alert">{code ? tError(code) : ""}</p>;
}

export function Chips<T extends string>({ label, value, items, onChange }: {
  label: string; value: T; items: { value: T; text: string; icon?: ReactNode }[]; onChange: (value: T) => void;
}) {
  return (
    <div className="chips" role="group" aria-label={label}>
      {items.map((item) => (
        <button type="button" key={item.value} aria-pressed={value === item.value} onClick={() => onChange(item.value)}>
          {item.icon}{item.text}
        </button>
      ))}
    </div>
  );
}
