interface ReviewStatCardProps {
    label: string;
    value: number;
    tone?: "navy" | "amber" | "green" | "red";
}

const TONES = {
    navy: "text-[#243b73]",
    amber: "text-amber-600",
    green: "text-emerald-600",
    red: "text-red-600",
};

/** Molecule: M1-style stat card. */
export default function ReviewStatCard({ label, value, tone = "navy" }: ReviewStatCardProps) {
    return (
        <div className="rounded-xl border border-[#dfe4ed] bg-white p-4 shadow-sm" aria-label={`${label}: ${value}`}>
            <p className="text-sm font-medium text-[#6d7688]">{label}</p>
            <p className={`mt-1 text-3xl font-bold ${TONES[tone]}`}>{value}</p>
        </div>
    );
}
