import Link from "next/link";
import { BookOpenIcon } from "@/components/Icons";

export function LogoMark({ size = "md" }: { size?: "sm" | "md" | "lg" }) {
  const box = { sm: "h-8 w-8", md: "h-9 w-9", lg: "h-14 w-14" }[size];
  const icon = { sm: "h-4 w-4", md: "h-5 w-5", lg: "h-7 w-7" }[size];
  return (
    <span className={`inline-flex ${box} items-center justify-center rounded-xl bg-indigo-600 text-white shadow-lg shadow-indigo-900/40`}>
      <BookOpenIcon className={icon} />
    </span>
  );
}

export function Logo() {
  return (
    <Link href="/" className="flex items-center gap-2.5">
      <LogoMark />
      <span className="text-xl font-extrabold tracking-tight">
        <span className="text-white">LMS</span>
        <span className="bg-gradient-to-r from-indigo-400 to-violet-400 bg-clip-text text-transparent">Enterprise</span>
      </span>
      <span className="rounded-md border border-slate-600 bg-slate-800/70 px-2 py-0.5 text-xs font-medium text-slate-300">
        team-6
      </span>
    </Link>
  );
}
