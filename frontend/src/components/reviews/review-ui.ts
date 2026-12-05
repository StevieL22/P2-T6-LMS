// Shared look for the M5 review screens (M1's palette: light grey page, white cards, navy primary).

export const reviewUi = {
    card: "rounded-xl border border-[#dfe4ed] bg-white p-5 shadow-sm",
    primaryButton:
        "inline-flex items-center justify-center rounded-lg bg-[#243b73] px-4 py-2 text-sm font-semibold text-white "
        + "transition hover:bg-[#192d5c] disabled:cursor-not-allowed disabled:opacity-50",
    secondaryButton:
        "inline-flex items-center justify-center rounded-lg border border-[#dfe4ed] bg-white px-4 py-2 text-sm "
        + "font-semibold text-[#334155] transition hover:bg-slate-50 disabled:cursor-not-allowed disabled:opacity-50",
    dangerButton:
        "inline-flex items-center justify-center rounded-lg border border-red-200 bg-white px-4 py-2 text-sm "
        + "font-semibold text-red-700 transition hover:bg-red-50 disabled:opacity-50",
    heading: "text-2xl font-bold text-[#172554]",
    sectionTitle: "text-lg font-semibold text-[#172554]",
    muted: "text-sm text-[#6d7688]",
    input:
        "w-full rounded-lg border border-[#dfe4ed] bg-white px-3 py-2 text-sm text-[#20283a] "
        + "focus:border-[#243b73] focus:outline-none focus:ring-2 focus:ring-[#243b73]/20",
    link: "font-semibold text-[#243b73] underline-offset-2 hover:underline",
};

/** "20 Nov 2026" (UTC, so every machine shows the same day). */
export function formatReviewDate(iso: string | null | undefined): string {
    if (!iso) return "";
    const date = new Date(iso);
    if (Number.isNaN(date.getTime())) return "";
    return date.toLocaleDateString("en-GB", { day: "numeric", month: "short", year: "numeric", timeZone: "UTC" });
}

export function pluralReviews(count: number): string {
    return `${count} review${count === 1 ? "" : "s"}`;
}
