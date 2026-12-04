/** Molecule: what to show when a list has nothing in it. */
export default function EmptyState({ message }: { message: string }) {
    return (
        <p className="rounded-lg border border-dashed border-[#dfe4ed] bg-white p-6 text-center text-sm text-[#64748b]">
            {message}
        </p>
    );
}
