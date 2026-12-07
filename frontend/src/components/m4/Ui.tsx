"use client";

import Link from "next/link";
import type { ReactNode } from "react";
import { isMockMode } from "@/services/m4Api";
import { DemoRoleBar } from "./DemoRoleBar";
import type { M4ApiError } from "@/services/m4Errors";

export const btn = {
  primary:
    "inline-flex items-center justify-center rounded-md bg-blue-700 px-4 py-2 text-sm font-semibold text-white hover:bg-blue-800 disabled:cursor-not-allowed disabled:opacity-50",
  secondary:
    "inline-flex items-center justify-center rounded-md border border-gray-300 bg-white px-4 py-2 text-sm font-semibold text-gray-800 hover:bg-gray-50 disabled:cursor-not-allowed disabled:opacity-50",
  danger:
    "inline-flex items-center justify-center rounded-md border border-red-300 bg-white px-3 py-1.5 text-sm font-medium text-red-700 hover:bg-red-50",
};

export const inputClass =
  "w-full rounded-md border border-gray-300 bg-white px-3 py-2 text-sm focus:border-blue-600 focus:outline-none focus:ring-1 focus:ring-blue-600";

export function PageShell({ title, back, actions, children }: {
  title: string;
  back?: { href: string; label: string };
  actions?: ReactNode;
  children: ReactNode;
}) {
  return (
    <main>
    <div className="mx-auto max-w-4xl">
      <nav className="mb-6 flex items-center gap-4 text-sm">
        <Link href="/" className="font-semibold text-gray-700 hover:underline">Home</Link>
        <Link href="/enrolments" className="text-blue-700 hover:underline">My enrolments</Link>
        <Link href="/login" className="text-blue-700 hover:underline">Sign in</Link>
        <DemoRoleBar />
      </nav>
      {isMockMode() && (
        <p className="mb-4 rounded-md bg-amber-50 px-3 py-2 text-xs text-amber-900" role="note">
          Demo data: NEXT_PUBLIC_M4_MOCK is on, so these screens use sample data instead of the backend.
        </p>
      )}
      {back && (
        <Link href={back.href} className="mb-2 inline-block text-sm text-blue-700 hover:underline">
          ← {back.label}
        </Link>
      )}
      <div className="mb-6 flex flex-wrap items-center justify-between gap-3">
        <h1 className="text-2xl font-bold text-gray-900">{title}</h1>
        {actions}
      </div>
      {children}
    </div>
    </main>
  );
}

export function Card({ children, className = "" }: { children: ReactNode; className?: string }) {
  return <div className={`rounded-lg border border-gray-200 bg-white p-5 shadow-sm ${className}`}>{children}</div>;
}

const BADGE_COLOURS: Record<string, string> = {
  ACTIVE: "bg-blue-100 text-blue-800",
  COMPLETED: "bg-green-100 text-green-800",
  CANCELLED: "bg-gray-200 text-gray-700",
  DRAFT: "bg-amber-100 text-amber-800",
  PUBLISHED: "bg-green-100 text-green-800",
  ARCHIVED: "bg-gray-200 text-gray-700",
  PASSED: "bg-green-100 text-green-800",
  FAILED: "bg-red-100 text-red-800",
};

export function StatusBadge({ status }: { status: string }) {
  const label = status.charAt(0) + status.slice(1).toLowerCase();
  return (
    <span className={`rounded-full px-2.5 py-0.5 text-xs font-semibold ${BADGE_COLOURS[status] ?? "bg-gray-100 text-gray-700"}`}>
      {label}
    </span>
  );
}

export function ErrorAlert({ error, children }: { error: M4ApiError | string; children?: ReactNode }) {
  const message = typeof error === "string" ? error : error.message;
  return (
    <div role="alert" className="mb-4 rounded-md border border-red-200 bg-red-50 px-4 py-3 text-sm text-red-800">
      <p>{message}</p>
      {typeof error !== "string" && error.fieldErrors.length > 0 && (
        <ul className="mt-2 list-disc pl-5">
          {error.fieldErrors.map((f) => (
            <li key={f.field}>{f.field}: {f.message}</li>
          ))}
        </ul>
      )}
      {typeof error !== "string" && error.status === 401 && !isMockMode() && (
        <p className="mt-2">
          <Link href="/login" className="font-semibold underline">Sign in</Link> to continue.
        </p>
      )}
      {children}
    </div>
  );
}

export function Loading({ label = "Loading…" }: { label?: string }) {
  return <p className="text-sm text-gray-500" aria-live="polite">{label}</p>;
}

export function InvalidId({ what }: { what: string }) {
  return <ErrorAlert error={`That ${what} link isn't valid.`} />;
}

export function formatDate(iso: string | null): string {
  if (!iso) return "—";
  return new Date(iso).toLocaleString(undefined, { dateStyle: "medium", timeStyle: "short" });
}
