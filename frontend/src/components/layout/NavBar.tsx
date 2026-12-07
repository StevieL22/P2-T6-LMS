import Link from "next/link";
import { Logo } from "./Logo";

export function Navbar() {
  return (
    <header className="sticky top-0 z-30 border-b border-white/5 bg-slate-900/70 backdrop-blur-md">
      <div className="mx-auto grid h-16 max-w-7xl grid-cols-3 items-center px-6">
        <Logo />
        <nav className="justify-self-center">
          <Link href="/catalogue" className="text-sm font-semibold text-slate-200 hover:text-white">
            Catalogue
          </Link>
        </nav>
        <div className="flex items-center gap-6 justify-self-end">
          <Link href="/login" className="text-sm font-semibold text-slate-200 hover:text-white">
            Sign in
          </Link>
          <Link
            href="/register"
            className="rounded-lg bg-indigo-600 px-4 py-2 text-sm font-semibold text-white shadow-lg shadow-indigo-900/40 hover:bg-indigo-500"
          >
            Get Started
          </Link>
        </div>
      </div>
    </header>
  );
}
