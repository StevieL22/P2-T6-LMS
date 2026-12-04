/** Atom: Passed / Failed / Not graded (in progress or expired). */
export default function PassFailBadge({ passed }: { passed: boolean | null }) {
    if (passed === null) {
        return <span className="rounded bg-gray-100 px-2 py-0.5 text-xs font-semibold text-gray-700">Not graded</span>;
    }
    return passed
        ? <span className="rounded bg-green-100 px-2 py-0.5 text-xs font-semibold text-green-800">Passed</span>
        : <span className="rounded bg-red-100 px-2 py-0.5 text-xs font-semibold text-red-800">Failed</span>;
}
