"use client";

import { MAX_RATING } from "@/types/review";

interface StarRatingProps {
    /** Current rating, 0 means none selected */
    value: number;
    /** When provided the stars are clickable; otherwise display only */
    onChange?: (rating: number) => void;
    size?: "sm" | "md" | "lg";
    label?: string;
}

const SIZES = { sm: "text-base", md: "text-2xl", lg: "text-3xl" };

/** Atom: five stars, read-only or selectable. Keyboard and screen-reader friendly. */
export default function StarRating({ value, onChange, size = "md", label = "Rating" }: StarRatingProps) {
    const stars = Array.from({ length: MAX_RATING }, (_, i) => i + 1);
    const rounded = Math.round(value);

    if (!onChange) {
        return (
            <span className={`${SIZES[size]} text-amber-500`} role="img" aria-label={`${value} out of ${MAX_RATING} stars`}>
                {stars.map((star) => (
                    <span key={star} aria-hidden="true">
                        {star <= rounded ? "★" : "☆"}
                    </span>
                ))}
            </span>
        );
    }

    return (
        <div role="radiogroup" aria-label={label} className={`${SIZES[size]} flex gap-1`}>
            {stars.map((star) => (
                <button
                    key={star}
                    type="button"
                    role="radio"
                    aria-checked={star === value}
                    aria-label={`${star} star${star > 1 ? "s" : ""}`}
                    onClick={() => onChange(star)}
                    className={`${star <= value ? "text-amber-500" : "text-gray-300"} hover:scale-110 transition-transform cursor-pointer bg-transparent border-0 p-0`}
                >
                    ★
                </button>
            ))}
        </div>
    );
}
