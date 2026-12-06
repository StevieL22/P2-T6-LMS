"use client";

import { useState } from "react";
import type { KeyboardEvent } from "react";

import { MAX_RATING } from "@/types/review";

interface ReviewStarsProps {
    /** Current rating; 0 = none picked yet. Averages like 4.5 are rounded for display. */
    value: number;
    /** When given, the stars are a picker (click, hover preview, arrow keys); otherwise display only. */
    onChange?: (rating: number) => void;
    size?: "sm" | "md" | "lg";
    label?: string;
}

const SIZES = { sm: "text-base", md: "text-2xl", lg: "text-4xl" };
const WORDS = ["", "Poor", "Fair", "Good", "Very good", "Excellent"];

/** Atom: five stars, read-only or an accessible picker (radiogroup with roving focus). */
export default function ReviewStars({ value, onChange, size = "md", label = "Rating" }: ReviewStarsProps) {
    const [hover, setHover] = useState(0);
    const stars = Array.from({ length: MAX_RATING }, (_, i) => i + 1);

    if (!onChange) {
        const rounded = Math.round(value);
        return (
            <span className={`${SIZES[size]} leading-none text-amber-500`} role="img"
                  aria-label={`${value} out of ${MAX_RATING} stars`}>
                {stars.map((star) => (
                    <span key={star} aria-hidden="true" className={star <= rounded ? "" : "text-slate-300"}>★</span>
                ))}
            </span>
        );
    }

    const shown = hover || value;

    function onKeyDown(event: KeyboardEvent<HTMLButtonElement>, star: number) {
        const next = event.key === "ArrowRight" || event.key === "ArrowUp" ? Math.min(MAX_RATING, star + 1)
            : event.key === "ArrowLeft" || event.key === "ArrowDown" ? Math.max(1, star - 1)
                : event.key === "Home" ? 1 : event.key === "End" ? MAX_RATING : 0;
        if (next) {
            event.preventDefault();
            onChange?.(next);
            const group = event.currentTarget.parentElement;
            group?.querySelectorAll<HTMLButtonElement>("button")[next - 1]?.focus();
        }
    }

    return (
        <div className="flex items-center gap-3">
            <div role="radiogroup" aria-label={label} className={`${SIZES[size]} flex gap-1 leading-none`}
                 onMouseLeave={() => setHover(0)}>
                {stars.map((star) => (
                    <button
                        key={star}
                        type="button"
                        role="radio"
                        aria-checked={star === value}
                        aria-label={`${star} star${star > 1 ? "s" : ""}`}
                        tabIndex={star === (value || 1) ? 0 : -1}
                        onClick={() => onChange(star)}
                        onMouseEnter={() => setHover(star)}
                        onKeyDown={(event) => onKeyDown(event, star)}
                        className={`${star <= shown ? "text-amber-500" : "text-slate-300"} cursor-pointer rounded border-0 `
                            + "bg-transparent p-0 transition-transform hover:scale-110 focus:outline-none "
                            + "focus-visible:ring-2 focus-visible:ring-[#243b73]"}
                    >
                        ★
                    </button>
                ))}
            </div>
            <span className="min-w-20 text-sm text-[#6d7688]" aria-live="polite">{WORDS[shown] ?? ""}</span>
        </div>
    );
}
