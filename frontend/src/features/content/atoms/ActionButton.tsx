import type { ButtonHTMLAttributes } from "react";

type Props = ButtonHTMLAttributes<HTMLButtonElement> & { primary?: boolean };

export function ActionButton({ className = "", type = "button", primary = false, ...props }: Props) {
  const color = primary
    ? "border-[#6558ef] bg-[#5546e5] text-white hover:bg-[#6759ef]"
    : "border-[#414e70] bg-[#26314f] text-[#eef1ff] hover:bg-[#344264]";
  return (
    <button
      {...props}
      type={type}
      className={`rounded-lg border px-3 py-2 text-sm font-semibold focus-visible:outline-2 focus-visible:outline-indigo-300 disabled:opacity-45 ${color} ${className}`}
    />
  );
}
