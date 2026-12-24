"use client";
import { MapPin } from "lucide-react";
import Link from "next/link";
import type { ReactNode } from "react";
import type { Listing } from "@/lib/api";
import { languageOf } from "@/lib/speech";
import { Picture, useListingText } from "./ui";
import { ListenButton } from "./Voice";

export function ListingCard({ listing, children }: { listing: Listing; children?: ReactNode }) {
  const { place, price, kind } = useListingText()(listing);
  return (
    <li className="card listing">
      <Link href={`/listing/${listing.id}`} className="listing-link">
        <Picture listing={listing} />
        <span className="listing-text">
          <span className="muted small-text">{kind}</span>
          <span className="listing-title" lang={languageOf(listing.title)}>{listing.title}</span>
          <span className="price">{price}</span>
          <span className="muted place"><MapPin aria-hidden />{place}</span>
        </span>
      </Link>
      <div className="listing-actions">
        <ListenButton name={listing.title} parts={[kind, listing.title, price, place]} />
        {children}
      </div>
    </li>
  );
}
