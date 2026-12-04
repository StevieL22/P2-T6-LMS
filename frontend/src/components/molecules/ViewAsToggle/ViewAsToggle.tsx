"use client";

import { setViewAs, useCurrentUser } from "@/services/assessment-session";
import type { ViewAs } from "@/services/assessment-session";

const OPTIONS: { value: ViewAs; label: string }[] = [
    { value: "TRAINER", label: "Trainer" },
    { value: "LEARNER", label: "Learner" },
];

/** Molecule (DEV ONLY): switch between the demo trainer and the demo learner. */
export default function ViewAsToggle() {
    const user = useCurrentUser();
    return (
        <div className="flex items-center gap-2 text-sm">
            <span className="font-medium">View as (dev):</span>
            {OPTIONS.map((option) => {
                const active = user.role === option.value;
                return (
                    <button key={option.value} type="button" aria-pressed={active} onClick={() => setViewAs(option.value)}
                            className={`rounded px-3 py-1 ${active ? "bg-blue-700 text-white" : "border border-gray-300"}`}>
                        {option.label}
                    </button>
                );
            })}
        </div>
    );
}
