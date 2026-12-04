/** Atom: a polite "loading" message that screen readers announce. */
export default function LoadingIndicator({ label }: { label: string }) {
    return <p role="status" className="text-gray-600">{label}</p>;
}
