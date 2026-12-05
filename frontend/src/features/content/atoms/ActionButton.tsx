import type { ButtonHTMLAttributes } from "react";

type Props = ButtonHTMLAttributes<HTMLButtonElement> & { primary?: boolean };

export function ActionButton({ className = "", type = "button", primary = false, ...props }: Props) {
  const variant = primary ? "ui-button ui-button--primary" : "ui-button";
  return (
    <button
      {...props}
      type={type}
      className={`${variant} ${className}`}
    />
  );
}
