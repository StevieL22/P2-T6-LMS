"use client";

import Link from "next/link";
import type { ReactNode } from "react";
import { isMockMode } from "@/services/m4Api";
import type { M4ApiError } from "@/services/m4Errors";

export const btn = {
  primary:
    "inline-flex items-center justify-center rounded-md bg-primary px-4 py-2 text-sm font-semibold text-white hover:bg-primary-hover disabled:cursor-not-allowed disabled:opacity-50",
  secondary:
    "inline-flex items-center justify-center rounded-md border border-border bg-surface px-4 py-2 text-sm font-semibold text-text-secondary hover:bg-surface-subtle disabled:cursor-not-allowed disabled:opacity-50",
  danger:
    "inline-flex items-center justify-center rounded-md border border-danger bg-surface px-3 py-1.5 text-sm font-medium text-danger hover:bg-danger-soft",
};

export const inputClass =
  "w-full rounded-md border border-border bg-surface px-3 py-2 text-sm text-text focus:border-primary focus:outline-none focus:ring-1 focus:ring-primary";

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
        <Link href="/courses" className="font-semibold text-text-secondary hover:underline">Courses</Link>
        <Link href="/enrolments" className="text-primary hover:underline">My enrolments</Link>
        <Link href="/auth" className="text-primary hover:underline">Sign in</Link>
      </nav>
      {isMockMode() && (
        <p className="mb-4 rounded-md bg-warning-soft px-3 py-2 text-xs text-warning" role="note">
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
  return <div className={`rounded-lg border border-border bg-surface p-5 shadow-sm ${className}`}>{children}</div>;
}

const BADGE_COLOURS: Record<string, string> = {
  ACTIVE: "bg-primary-soft text-primary",
  COMPLETED: "bg-success-soft text-success",
  CANCELLED: "bg-surface-subtle text-muted",
  DRAFT: "bg-warning-soft text-warning",
  PUBLISHED: "bg-success-soft text-success",
  ARCHIVED: "bg-surface-subtle text-muted",
  PASSED: "bg-success-soft text-success",
  FAILED: "bg-danger-soft text-danger",
};

export function StatusBadge({ status }: { status: string }) {
  const label = status.charAt(0) + status.slice(1).toLowerCase();
  return (
    <span className={`rounded-full px-2.5 py-0.5 text-xs font-semibold ${BADGE_COLOURS[status] ?? "bg-surface-subtle text-muted"}`}>
      {label}
    </span>
  );
}

export function ErrorAlert({ error, children }: { error: M4ApiError | string; children?: ReactNode }) {
  const message = typeof error === "string" ? error : error.message;
  return (
    <div role="alert" className="mb-4 rounded-md border border-danger bg-danger-soft px-4 py-3 text-sm text-danger">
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
          <Link href="/auth" className="font-semibold underline">Sign in</Link> to continue.
        </p>
      )}
      {children}
    </div>
  );
}

export function Loading({ label = "Loading…" }: { label?: string }) {
  return <p className="text-sm text-muted" aria-live="polite">{label}</p>;
}

export function InvalidId({ what }: { what: string }) {
  return <ErrorAlert error={`That ${what} link isn't valid.`} />;
}

export function formatDate(iso: string | null): string {
  if (!iso) return "—";
  return new Date(iso).toLocaleString(undefined, { dateStyle: "medium", timeStyle: "short" });
}
