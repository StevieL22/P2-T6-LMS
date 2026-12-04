import type { ReactNode } from "react";

export const inputStyle = "w-full rounded-lg border border-[#465272] bg-[#151d34] px-3 py-2 text-[#eef1ff] focus-visible:outline-2 focus-visible:outline-indigo-300";

export function Field({ label, children }: { label: string; children: ReactNode }) {
  return (
    <label className="grid gap-1 text-sm font-medium">
      <span>{label}</span>
      {children}
    </label>
  );
}
