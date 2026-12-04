"use client";

import { setViewAs, useCurrentUser } from "@/services/assessment-session";
import type { ViewAs } from "@/services/assessment-session";
import { ui } from "@/styles/assessment-ui";

const OPTIONS: { value: ViewAs; label: string }[] = [
    { value: "TRAINER", label: "Trainer" },
    { value: "LEARNER", label: "Learner" },
];

/** Molecule (DEV ONLY): switch between the demo trainer and learner - a segmented control like M1's "Sign in | Register". */
export default function ViewAsToggle() {
    const user = useCurrentUser();
    return (
        <div className="flex flex-wrap items-center gap-3">
            <span className="text-xs font-bold uppercase tracking-[0.04em] text-[#64748b]">View as (dev)</span>
            <div className={ui.tabs}>
                {OPTIONS.map((option) => {
                    const active = user.role === option.value;
                    return (
                        <button key={option.value} type="button" aria-pressed={active} onClick={() => setViewAs(option.value)}
                                className={`${ui.tab} ${active ? ui.tabActive : "hover:text-[#243b73]"}`}>
                            {option.label}
                        </button>
                    );
                })}
            </div>
        </div>
    );
}
