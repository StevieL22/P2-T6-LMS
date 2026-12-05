"use client";

import Link from "next/link";
import type { ReactNode } from "react";

import AuthenticatedNav from "@/components/layout/AuthenticatedNav";
import { useAuth } from "@/contexts/AuthContext";

export function ContentShell({ children }: { children: ReactNode }) {
  const { user } = useAuth();
  const standaloneDemo = process.env.NEXT_PUBLIC_M3_DEMO === "true";

  return (
    <div className="min-h-svh bg-background text-text">
      {user && !standaloneDemo ? (
        <AuthenticatedNav />
      ) : standaloneDemo ? (
        <header className="border-b border-border bg-surface">
          <div className="mx-auto flex max-w-6xl flex-wrap items-center justify-between gap-3 px-5 py-4">
            <Link href="/content" className="flex items-center gap-3 font-bold text-primary">
              <span className="rounded-md bg-primary-soft px-2.5 py-1.5 text-xs text-primary">M3</span>
              Team 6 LMS
            </Link>
            <Link href="/content" className="text-sm font-semibold text-primary hover:text-primary-hover">Learning content</Link>
          </div>
        </header>
      ) : null}
      <div role="main" className="mx-auto max-w-6xl px-5 py-8 md:py-12">{children}</div>
    </div>
  );
}
