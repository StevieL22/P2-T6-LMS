"use client";

import Link from "next/link";
import { useRouter, useSearchParams } from "next/navigation";
import { useState, type FormEvent } from "react";
import { LockIcon, UserIcon } from "@/components/Icons";
import { LogoMark } from "@/components/layout/Logo";
import { DEMO_ACCOUNTS, isDemoRole, login, type DemoRole } from "./authService";

const DEMO_BUTTONS: { role: DemoRole; label: string; colour: string }[] = [
  { role: "learner", label: "Learner", colour: "text-indigo-200" },
  { role: "trainer", label: "Trainer", colour: "text-emerald-300" },
  { role: "admin", label: "Admin", colour: "text-rose-300" },
];

const inputClass =
  "w-full rounded-lg border border-indigo-900/60 bg-indigo-950/80 py-2.5 pr-3 pl-10 text-sm text-white placeholder-slate-400 focus:border-indigo-500 focus:outline-none focus:ring-1 focus:ring-indigo-500";

export function LoginForm() {
  const router = useRouter();
  const searchParams = useSearchParams();
  const initialRole = searchParams.get("role");
  const preset = isDemoRole(initialRole) ? DEMO_ACCOUNTS[initialRole] : null;

  const [username, setUsername] = useState<string>(preset?.username ?? "");
  const [password, setPassword] = useState<string>(preset?.password ?? "");
  const [error, setError] = useState<string | null>(null);
  const [submitting, setSubmitting] = useState(false);

  function fillDemo(role: DemoRole) {
    setUsername(DEMO_ACCOUNTS[role].username);
    setPassword(DEMO_ACCOUNTS[role].password);
    setError(null);
  }

  async function handleSubmit(e: FormEvent) {
    e.preventDefault();
    if (!username.trim() || !password) {
      setError("Enter your username or email and password.");
      return;
    }
    setSubmitting(true);
    setError(null);
    try {
      await login(username.trim(), password);
      router.push("/");
    } catch (err) {
      setError(err instanceof Error ? err.message : "Sign in failed. Please try again.");
      setSubmitting(false);
    }
  }

  return (
    <div className="w-full max-w-[30rem] rounded-2xl border border-slate-500/30 bg-slate-600/25 px-8 py-9 shadow-2xl backdrop-blur-sm">
      <div className="mb-6 flex flex-col items-center text-center">
        <LogoMark size="lg" />
        <h1 className="mt-4 text-2xl font-extrabold text-white">Sign in to Enterprise LMS</h1>
        <p className="mt-1.5 text-sm text-slate-300">Enter your credentials or choose a preloaded demo persona</p>
      </div>

      <form onSubmit={handleSubmit} noValidate className="space-y-4">
        {error && (
          <p role="alert" className="rounded-lg border border-rose-500/40 bg-rose-500/10 px-3 py-2 text-sm text-rose-200">
            {error}
          </p>
        )}
        <div>
          <label htmlFor="username" className="mb-1.5 block text-sm font-semibold text-white">
            Username or Email
          </label>
          <div className="relative">
            <UserIcon className="pointer-events-none absolute top-1/2 left-3 h-4 w-4 -translate-y-1/2 text-slate-300" />
            <input
              id="username"
              name="username"
              autoComplete="username"
              className={inputClass}
              value={username}
              onChange={(e) => setUsername(e.target.value)}
            />
          </div>
        </div>
        <div>
          <label htmlFor="password" className="mb-1.5 block text-sm font-semibold text-white">
            Password
          </label>
          <div className="relative">
            <LockIcon className="pointer-events-none absolute top-1/2 left-3 h-4 w-4 -translate-y-1/2 text-slate-300" />
            <input
              id="password"
              name="password"
              type="password"
              autoComplete="current-password"
              className={inputClass}
              value={password}
              onChange={(e) => setPassword(e.target.value)}
            />
          </div>
        </div>
        <button
          type="submit"
          disabled={submitting}
          className="w-full rounded-lg bg-indigo-600 py-3 text-sm font-semibold text-white shadow-lg shadow-indigo-900/50 hover:bg-indigo-500 disabled:cursor-not-allowed disabled:opacity-60"
        >
          {submitting ? "Signing in…" : "Sign In"}
        </button>
      </form>

      <div className="mt-6 border-t border-slate-500/30 pt-4">
        <p className="mb-3 text-center text-xs font-bold tracking-wider text-slate-300 uppercase">One-Click Demo Credentials</p>
        <div className="grid grid-cols-3 gap-2">
          {DEMO_BUTTONS.map((b) => (
            <button
              key={b.role}
              type="button"
              onClick={() => fillDemo(b.role)}
              className={`rounded-lg border border-slate-400/30 bg-slate-500/30 py-2 text-xs font-semibold hover:bg-slate-500/50 ${b.colour}`}
            >
              {b.label}
            </button>
          ))}
        </div>
      </div>

      <p className="mt-6 text-center text-sm text-slate-300">
        Don&apos;t have an account?{" "}
        <Link href="/register" className="font-semibold text-indigo-300 hover:text-indigo-200">
          Create account
        </Link>
      </p>
    </div>
  );
}
