/** Atom: a polite "loading" message that screen readers announce. */
export default function LoadingIndicator({ label }: { label: string }) {
    return (
        <p role="status" className="flex items-center gap-2 text-sm text-[#64748b]">
            <span aria-hidden="true" className="h-4 w-4 animate-spin rounded-full border-2 border-[#dfe4ed] border-t-[#243b73]" />
            {label}
        </p>
    );
}
