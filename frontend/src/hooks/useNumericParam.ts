"use client";

import { useParams } from "next/navigation";

/** Reads a numeric dynamic route segment, e.g. [courseId]. Returns NaN if missing or not a number. */
export function useNumericParam(name: string): number {
  const params = useParams<Record<string, string>>();
  const raw = params?.[name];
  return raw && /^\d+$/.test(raw) ? Number(raw) : NaN;
}
