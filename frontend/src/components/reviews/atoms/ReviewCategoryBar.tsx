import { MAX_RATING } from "@/types/review";

/** Atom: one feedback category as a horizontal bar (value out of 5). "-" when nobody rated it. */
export default function ReviewCategoryBar({ label, value }: { label: string; value: number | null }) {
    const width = value === null ? 0 : (value / MAX_RATING) * 100;
    return (
        <div className="flex items-center gap-3 text-sm" aria-label={value === null ? `${label}: no answers` : `${label}: ${value.toFixed(1)} out of 5`}>
            <span className="w-28 shrink-0 font-medium text-text-secondary">{label}</span>
            <span className="h-2.5 flex-1 overflow-hidden rounded-full bg-primary-soft" aria-hidden="true">
                <span className="block h-full rounded-full bg-primary" style={{ width: `${width}%` }} />
            </span>
            <span className="w-8 text-right font-semibold text-text" aria-hidden="true">{value === null ? "-" : value.toFixed(1)}</span>
        </div>
    );
}
