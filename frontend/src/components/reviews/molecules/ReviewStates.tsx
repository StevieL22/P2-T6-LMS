import type { ReactNode } from "react";

import { reviewUi } from "@/components/reviews/review-ui";

/** Molecules: the loading / error / empty states every review screen uses. */
export function ReviewLoading({ label = "Loading..." }: { label?: string }) {
    return (
        <div role="status" className="flex items-center gap-3 py-8 text-[#6d7688]">
            <span className="h-5 w-5 animate-spin rounded-full border-2 border-[#dfe4ed] border-t-[#243b73]" aria-hidden="true" />
            {label}
        </div>
    );
}

export function ReviewErrorBox({ message, onRetry, children }: { message: string; onRetry?: () => void; children?: ReactNode }) {
    return (
        <div role="alert" className="rounded-xl border border-red-200 bg-red-50 p-4 text-red-800">
            <p className="font-medium">{message}</p>
            {(onRetry || children) && (
                <div className="mt-3 flex flex-wrap gap-3">
                    {onRetry && <button type="button" className={reviewUi.secondaryButton} onClick={onRetry}>Try again</button>}
                    {children}
                </div>
            )}
        </div>
    );
}

export function ReviewEmpty({ title, children }: { title: string; children?: ReactNode }) {
    return (
        <div className="rounded-xl border border-dashed border-[#dfe4ed] bg-white/60 p-6 text-center">
            <p className="font-semibold text-[#20283a]">{title}</p>
            {children && <div className={`${reviewUi.muted} mt-1`}>{children}</div>}
        </div>
    );
}
