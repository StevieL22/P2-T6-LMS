// Shared look for the M5 review screens. Uses develop's design tokens from globals.css (read only):
// ui-button / form-control / page-title classes and the --primary, --border, --muted colours.

export const reviewUi = {
    card: "rounded-xl border border-border bg-surface p-5 shadow-[0_8px_30px_rgb(28_42_76/6%)]",
    primaryButton: "ui-button ui-button--primary",
    secondaryButton: "ui-button",
    dangerButton:
        "inline-flex items-center justify-center rounded-lg border border-red-200 bg-white px-4 py-2 text-sm "
        + "font-semibold text-red-700 transition hover:bg-red-50 disabled:opacity-50",
    heading: "page-title",
    sectionTitle: "text-lg font-semibold text-primary",
    muted: "text-sm text-muted",
    input: "form-control text-sm",
    link: "font-semibold text-primary underline-offset-2 hover:underline",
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
