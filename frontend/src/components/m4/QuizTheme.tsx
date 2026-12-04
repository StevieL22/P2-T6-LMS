"use client";

import Link from "next/link";
import type { ReactNode } from "react";
import { isMockMode } from "@/services/m4Api";
import { DemoRoleBar } from "./DemoRoleBar";

/*
 * Visual theme for the Student Management assessment screens ("Quiz Lab"):
 * a deep-teal hero band, amber accents, lettered answer tiles and a score ring.
 * Only the assessment screens use it; enrolment screens keep the shared Ui.tsx look.
 */

export const quiz = {
  primary:
    "inline-flex items-center justify-center gap-2 rounded-full bg-amber-400 px-5 py-2 text-sm font-bold text-teal-950 shadow-sm hover:bg-amber-300 disabled:cursor-not-allowed disabled:opacity-50",
  ghost:
    "inline-flex items-center justify-center gap-2 rounded-full border border-teal-700 px-5 py-2 text-sm font-semibold text-teal-800 hover:bg-teal-50 disabled:cursor-not-allowed disabled:opacity-50",
  onDark:
    "inline-flex items-center justify-center gap-2 rounded-full border border-teal-300/60 px-5 py-2 text-sm font-semibold text-teal-50 hover:bg-teal-800",
  danger:
    "inline-flex items-center justify-center rounded-full px-3 py-1 text-xs font-semibold text-rose-700 hover:bg-rose-50",
  panel: "rounded-2xl border border-teal-100 bg-white p-5 shadow-[0_1px_0_0_rgba(19,78,74,0.08)]",
  input:
    "mt-1 w-full rounded-lg border border-teal-200 bg-teal-50/40 px-3 py-2 text-sm text-slate-900 focus:border-amber-500 focus:bg-white focus:outline-none focus:ring-2 focus:ring-amber-200",
  label: "block text-xs font-bold uppercase tracking-wider text-teal-800",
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
          <Link href="/" className="font-semibold text-slate-700 hover:underline">Home</Link>
          <Link href="/enrolments" className="text-teal-800 hover:underline">My enrolments</Link>
          <Link href="/login" className="text-teal-800 hover:underline">Sign in</Link>
          <DemoRoleBar />
        </nav>
        {isMockMode() && (
          <p className="mb-4 rounded-md bg-amber-50 px-3 py-2 text-xs text-amber-900" role="note">
            Demo data: NEXT_PUBLIC_M4_MOCK is on, so these screens use sample data instead of the backend.
          </p>
        )}
        <header className="relative mb-6 overflow-hidden rounded-3xl bg-teal-950 px-7 py-6 text-teal-50">
          <div aria-hidden className="pointer-events-none absolute -right-10 -top-16 h-48 w-48 rounded-full border-[18px] border-amber-400/20" />
          <div aria-hidden className="pointer-events-none absolute -bottom-20 right-24 h-40 w-40 rounded-full bg-teal-800/50" />
          {back && (
            <Link href={back.href} className="relative mb-3 inline-block text-xs font-semibold uppercase tracking-wider text-teal-300 hover:text-amber-300">
              ← {back.label}
            </Link>
          )}
          <p className="relative text-xs font-bold uppercase tracking-[0.2em] text-amber-300">{eyebrow}</p>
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
    <div className={`rounded-xl px-4 py-2 ${dark ? "bg-teal-900/70" : "bg-teal-50"}`}>
      <dt className={`text-[11px] font-bold uppercase tracking-wider ${dark ? "text-teal-300" : "text-teal-700"}`}>{label}</dt>
      <dd className={`text-lg font-bold ${dark ? "text-white" : "text-teal-950"}`}>{value}</dd>
    </div>
  );
}

/** A, B, C… badge for answer options. Decorative: the option text is the accessible name. */
export function LetterChip({ index, state = "idle" }: { index: number; state?: "idle" | "selected" | "correct" | "wrong" }) {
  const colours = {
    idle: "border-teal-300 bg-white text-teal-800",
    selected: "border-amber-500 bg-amber-400 text-teal-950",
    correct: "border-emerald-600 bg-emerald-600 text-white",
    wrong: "border-rose-600 bg-rose-600 text-white",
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
      <circle cx="64" cy="64" r={r} fill="none" stroke="#ccfbf1" strokeWidth="12" />
      <circle
        cx="64" cy="64" r={r} fill="none" strokeWidth="12" strokeLinecap="round"
        stroke={passed ? "#059669" : "#e11d48"}
        strokeDasharray={`${(pct / 100) * c} ${c}`}
        transform="rotate(-90 64 64)"
      />
      <line x1={tx(40)} y1={ty(40)} x2={tx(64)} y2={ty(64)} stroke="#f59e0b" strokeWidth="3" />
      <text x="64" y="62" textAnchor="middle" className="fill-teal-950" fontSize="22" fontWeight="700">{pct}%</text>
      <text x="64" y="80" textAnchor="middle" className="fill-teal-700" fontSize="9" fontWeight="700" letterSpacing="1">PASS {passMark}%</text>
    </svg>
  );
}
