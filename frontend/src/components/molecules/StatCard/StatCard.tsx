import { ui } from "@/styles/assessment-ui";

/** Molecule: one number with a label, like M1's admin stat cards. */
export default function StatCard({ label, value }: { label: string; value: number | string }) {
    return (
        <div className={ui.card} aria-label={label} role="group">
            <p className="mb-3 text-[13px] font-semibold text-[#64748b]">{label}</p>
            <p className="text-[30px] font-bold leading-none text-[#172554]">{value}</p>
        </div>
    );
}
