"use client";

import { useEffect, useRef, useState } from "react";

interface CountdownTimerProps {
    /** The SERVER's deadline (ISO). null = no time limit. */
    deadlineAt: string | null;
    onExpire: () => void;
}

function format(ms: number): string {
    // Round UP: "15:00" stays until a full second has passed, like a normal countdown clock.
    const totalSeconds = Math.max(0, Math.ceil(ms / 1000));
    const minutes = Math.floor(totalSeconds / 60);
    const seconds = totalSeconds % 60;
    return `${String(minutes).padStart(2, "0")}:${String(seconds).padStart(2, "0")}`;
}

/**
 * Atom: counts down to the server's deadline. DISPLAY ONLY - the backend checks the real deadline
 * on submit, so changing the clock in the browser cannot give extra time.
 */
export default function CountdownTimer({ deadlineAt, onExpire }: CountdownTimerProps) {
    const deadline = deadlineAt ? new Date(deadlineAt).getTime() : null;
    const [remaining, setRemaining] = useState(() => (deadline === null ? 0 : deadline - Date.now()));
    const onExpireRef = useRef(onExpire);

    useEffect(() => {
        onExpireRef.current = onExpire;
    });

    useEffect(() => {
        if (deadline === null) return undefined;
        let fired = false;
        const id = setInterval(() => {
            const left = deadline - Date.now();
            setRemaining(left);
            if (left <= 0 && !fired) {
                fired = true;
                clearInterval(id);
                onExpireRef.current();
            }
        }, 1000);
        return () => clearInterval(id);
    }, [deadline]);

    if (deadline === null) {
        return <p className="text-sm text-[#64748b]">No time limit</p>;
    }
    const warning = remaining < 60_000;
    return (
        <p role="timer" aria-live="off" data-warning={warning ? "true" : "false"}
           className={`rounded-full px-3 py-1 font-mono text-sm font-semibold ${warning ? "bg-[#fee2e2] text-[#991b1b]" : "bg-[#f1f5f9] text-[#172554]"}`}>
            {remaining <= 0 ? "Time is up" : `Time left: ${format(remaining)}`}
        </p>
    );
}
