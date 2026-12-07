"use client";

import Link from "next/link";
import type { ReactNode } from "react";
import { isMockMode } from "@/services/m4Api";

export const quiz = {
  primary:
    "inline-flex items-center justify-center gap-2 rounded-md bg-primary px-5 py-2 text-sm font-semibold text-white shadow-sm hover:bg-primary-hover disabled:cursor-not-allowed disabled:opacity-50",
  ghost:
    "inline-flex items-center justify-center gap-2 rounded-md border border-border bg-surface px-5 py-2 text-sm font-semibold text-primary hover:bg-primary-soft disabled:cursor-not-allowed disabled:opacity-50",
  onDark:
    "inline-flex items-center justify-center gap-2 rounded-md border border-primary-soft px-5 py-2 text-sm font-semibold text-white hover:bg-primary-hover",
  danger:
    "inline-flex items-center justify-center rounded-md px-3 py-1 text-xs font-semibold text-danger hover:bg-danger-soft",
  panel: "rounded-xl border border-border bg-surface p-5 shadow-sm",
  input:
    "mt-1 w-full rounded-md border border-border bg-surface-subtle px-3 py-2 text-sm text-text focus:border-primary focus:bg-surface focus:outline-none focus:ring-2 focus:ring-primary-soft",
  label: "block text-xs font-bold uppercase tracking-wider text-primary",
};

/** Page frame for assessment screens: nav, demo note, teal hero with eyebrow/title, then content. */
export function QuizShell({ eyebrow, title, back, actions, meta, children }: {
  eyebrow: string;
  title: string;
  back?: { href: string; label: string };
  actions?: ReactNode;
  meta?: ReactNode;
  children: ReactNode;
}) {
  return (
    <main>
      <div className="mx-auto max-w-5xl">
        <nav className="mb-4 flex items-center gap-4 text-sm">
          <Link href="/courses" className="font-semibold text-text-secondary hover:underline">Courses</Link>
          <Link href="/enrolments" className="text-primary hover:underline">My enrolments</Link>
          <Link href="/auth" className="text-primary hover:underline">Sign in</Link>
        </nav>
        {isMockMode() && (
          <p className="mb-4 rounded-md bg-warning-soft px-3 py-2 text-xs text-warning" role="note">
            Demo data: NEXT_PUBLIC_M4_MOCK is on, so these screens use sample data instead of the backend.
          </p>
        )}
        <header className="relative mb-6 overflow-hidden rounded-xl bg-primary px-7 py-6 text-white">
          <div aria-hidden className="pointer-events-none absolute -right-10 -top-16 h-48 w-48 rounded-full border-[18px] border-white/20" />
          <div aria-hidden className="pointer-events-none absolute -bottom-20 right-24 h-40 w-40 rounded-full bg-primary-hover/50" />
          {back && (
            <Link href={back.href} className="relative mb-3 inline-block text-xs font-semibold uppercase tracking-wider text-primary-soft hover:text-white">
              ← {back.label}
            </Link>
          )}
          <p className="relative text-xs font-bold uppercase tracking-[0.2em] text-primary-soft">{eyebrow}</p>
          <div className="relative mt-1 flex flex-wrap items-end justify-between gap-4">
            <h1 className="font-serif text-3xl font-bold leading-tight">{title}</h1>
            {actions && <div className="flex flex-wrap gap-2">{actions}</div>}
          </div>
          {meta && <div className="relative mt-4">{meta}</div>}
        </header>
        {children}
      </div>
    </main>
  );
}

/** Small stat used in hero bands and summaries. */
export function Stat({ label, value, dark = false }: { label: string; value: ReactNode; dark?: boolean }) {
  return (
    <div className={`rounded-lg px-4 py-2 ${dark ? "bg-primary-hover/70" : "bg-primary-soft"}`}>
      <dt className={`text-[11px] font-bold uppercase tracking-wider ${dark ? "text-primary-soft" : "text-primary"}`}>{label}</dt>
      <dd className={`text-lg font-bold ${dark ? "text-white" : "text-text"}`}>{value}</dd>
    </div>
  );
}

/** A, B, C… badge for answer options. Decorative: the option text is the accessible name. */
export function LetterChip({ index, state = "idle" }: { index: number; state?: "idle" | "selected" | "correct" | "wrong" }) {
  const colours = {
    idle: "border-border bg-surface text-primary",
    selected: "border-primary bg-primary text-white",
    correct: "border-success bg-success text-white",
    wrong: "border-danger bg-danger text-white",
  }[state];
  return (
    <span aria-hidden className={`inline-flex h-8 w-8 shrink-0 items-center justify-center rounded-lg border-2 font-mono text-sm font-bold ${colours}`}>
      {String.fromCharCode(65 + index)}
    </span>
  );
}

/** Donut showing the score, with a tick at the pass mark. */
export function ScoreRing({ percent, passMark, passed }: { percent: number; passMark: number; passed: boolean }) {
  const r = 52;
  const c = 2 * Math.PI * r;
  const pct = Math.max(0, Math.min(100, percent));
  const tickAngle = (passMark / 100) * 2 * Math.PI - Math.PI / 2;
  const tx = (rr: number) => 64 + rr * Math.cos(tickAngle);
  const ty = (rr: number) => 64 + rr * Math.sin(tickAngle);
  return (
    <svg viewBox="0 0 128 128" className="h-36 w-36" role="img" aria-label={`Score ${pct}%, pass mark ${passMark}%`}>
      <circle cx="64" cy="64" r={r} fill="none" stroke="var(--primary-soft)" strokeWidth="12" />
      <circle
        cx="64" cy="64" r={r} fill="none" strokeWidth="12" strokeLinecap="round"
        stroke={passed ? "var(--success)" : "var(--danger)"}
        strokeDasharray={`${(pct / 100) * c} ${c}`}
        transform="rotate(-90 64 64)"
      />
      <line x1={tx(40)} y1={ty(40)} x2={tx(64)} y2={ty(64)} stroke="var(--warning)" strokeWidth="3" />
      <text x="64" y="62" textAnchor="middle" fill="var(--text)" fontSize="22" fontWeight="700">{pct}%</text>
      <text x="64" y="80" textAnchor="middle" fill="var(--primary)" fontSize="9" fontWeight="700" letterSpacing="1">PASS {passMark}%</text>
    </svg>
  );
}
