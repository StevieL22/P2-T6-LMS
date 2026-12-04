/** Reads a numeric id from a route segment; null if it is missing or not a positive whole number. */
export function parseId(value: string | string[] | undefined): number | null {
    if (typeof value !== "string" || !/^\d+$/.test(value)) return null;
    const id = Number(value);
    return id > 0 ? id : null;
}

/** "2026-12-31T17:00" (local time, for <input type="datetime-local">) from an ISO date, or "". */
export function toLocalInput(iso: string | null): string {
    if (!iso) return "";
    const date = new Date(iso);
    const pad = (n: number) => String(n).padStart(2, "0");
    return `${date.getFullYear()}-${pad(date.getMonth() + 1)}-${pad(date.getDate())}T${pad(date.getHours())}:${pad(date.getMinutes())}`;
}

/** ISO date from a datetime-local value, or null when empty. */
export function fromLocalInput(value: string): string | null {
    return value ? new Date(value).toISOString() : null;
}

export function formatDate(iso: string | null): string {
    return iso ? new Date(iso).toLocaleString() : "-";
}
