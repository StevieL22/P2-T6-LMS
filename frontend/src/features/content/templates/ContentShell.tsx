import Link from "next/link";
import type { ReactNode } from "react";

/** Keeps the dark M3 workspace theme local to the three content routes. */
export function ContentShell({ children }: { children: ReactNode }) {
  return (
    <div className="min-h-svh bg-[#101629] bg-[radial-gradient(ellipse_at_42%_0%,#23264a_0%,transparent_48%)] text-[#eef1ff] [color-scheme:dark]">
      <header className="border-b border-[#2b3553] bg-[#161e34]">
        <div className="mx-auto flex max-w-6xl flex-wrap items-center justify-between gap-3 px-5 py-4">
          <Link href="/content" className="flex items-center gap-3 font-bold text-white">
            <span className="rounded-lg bg-[#5749e8] px-2.5 py-1.5 text-xs text-white">M3</span>
            Team 6 LMS
          </Link>
          <Link href="/content" className="text-sm font-semibold text-indigo-200 hover:text-white">Learning content</Link>
        </div>
      </header>
      <div role="main" className="mx-auto max-w-6xl px-5 py-8 md:py-12">{children}</div>
    </div>
  );
}
