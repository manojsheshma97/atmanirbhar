"use client";
import { useCallback, useEffect, useState } from "react";

export type Kind = "JOB" | "PRODUCT" | "SERVICE";
export type Unit = "HOUR" | "DAY" | "MONTH" | "PIECE" | "KG" | "WORK";
export type Option = { code: string; en: string; hi: string };
export type Options = { categories: Option[]; cities: Option[] };
export type Me = { phone: string; name: string | null; admin: boolean };
export type Listing = {
  id: string; ownerName: string; kind: Kind; title: string; description: string; category: string; city: string;
  locality: string; price: number; unit: Unit; photoId: string | null;
  status: "PENDING" | "LIVE" | "REJECTED" | "CLOSED"; rejectReason: string | null; version: number; postedOn: string;
};
type RequestStatus = "SENT" | "ACCEPTED" | "DECLINED";
export type Received = { id: string; listingId: string; name: string; message: string; status: RequestStatus; phone: string | null };
export type Sent = { id: string; listingId: string; title: string; kind: Kind; name: string; status: RequestStatus; phone: string | null };
export const REASONS = ["MONEY", "FAKE", "WRONG", "UNSAFE", "OTHER"] as const;
export type Reason = (typeof REASONS)[number];
export type ReviewItem = { listing: Listing; reports: { reason: Reason; count: number }[] };
export type ReviewQueue = { pending: ReviewItem[]; reported: ReviewItem[] };
export type Activity = { listings: Listing[]; received: Received[]; sent: Sent[] };

/** `code` is a key in the error list in words.ts. */
export class ApiError extends Error {
  constructor(readonly code: string) {
    super(code);
  }
}

export async function api<T>(path: string, options: { method?: string; body?: unknown; signal?: AbortSignal } = {}): Promise<T> {
  const { method = "GET", body, signal } = options;
  const isForm = body instanceof FormData;
  let response: Response;
  try {
    response = await fetch(`/api${path}`, {
      method,
      signal,
      headers: { "X-Atmanirbhar": "1", ...(body && !isForm ? { "Content-Type": "application/json" } : {}) },
      body: isForm ? body : body ? JSON.stringify(body) : undefined,
    });
  } catch (error) {
    if (signal?.aborted) throw error;
    throw new ApiError("offline");
  }
  const text = await response.text();
  if (!response.ok) {
    let code = response.status === 413 ? "photo_invalid" : response.status < 500 ? "invalid" : "offline";
    try {
      code = JSON.parse(text).code ?? code;
    } catch {
      // Not JSON, so keep the general message.
    }
    throw new ApiError(code);
  }
  return (text ? JSON.parse(text) : null) as T;
}

export const errorCode = (error: unknown): string => (error instanceof ApiError ? error.code : "offline");

/** Loads a path and reloads when it changes. A null path loads nothing. */
export function useApi<T>(path: string | null) {
  const [result, setResult] = useState<{ path: string | null; data?: T; error?: string }>({ path: null });
  const [turn, setTurn] = useState(0);
  useEffect(() => {
    if (path === null) return;
    const stop = new AbortController();
    api<T>(path, { signal: stop.signal }).then(
      (data) => setResult({ path, data }),
      (error) => stop.signal.aborted || setResult({ path, error: errorCode(error) }),
    );
    return () => stop.abort();
  }, [path, turn]);
  const reload = useCallback(() => setTurn((n) => n + 1), []);
  const current = result.path === path ? result : undefined;
  return { data: current?.data, error: current?.error, reload };
}
