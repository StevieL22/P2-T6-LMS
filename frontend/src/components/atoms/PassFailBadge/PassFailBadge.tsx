import { ui } from "@/styles/assessment-ui";

/** Atom: Passed / Failed / Not graded (in progress or expired) as a small pill. */
export default function PassFailBadge({ passed }: { passed: boolean | null }) {
    if (passed === null) return <span className={`${ui.pill} ${ui.pillGray}`}>Not graded</span>;
    return passed
        ? <span className={`${ui.pill} ${ui.pillGreen}`}>Passed</span>
        : <span className={`${ui.pill} ${ui.pillRed}`}>Failed</span>;
}
