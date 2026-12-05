"use client";

import type { ReactNode } from "react";

import AuthenticatedNav from "@/components/layout/AuthenticatedNav";

export function ContentShell({ children }: { children: ReactNode }) {
  return (
    <div className="min-h-svh bg-background text-text">
      <AuthenticatedNav />
      <div role="main" className="mx-auto max-w-6xl px-5 py-8 md:py-12">{children}</div>
    </div>
  );
}
