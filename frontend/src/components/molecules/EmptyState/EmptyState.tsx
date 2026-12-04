/** Molecule: what to show when a list has nothing in it. */
export default function EmptyState({ message }: { message: string }) {
    return <p className="rounded border border-dashed border-gray-300 p-4 text-center text-gray-500">{message}</p>;
}
