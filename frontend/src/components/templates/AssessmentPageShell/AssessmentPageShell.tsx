import type { ReactNode } from "react";

import { ui } from "@/styles/assessment-ui";

const WIDTHS = { narrow: "max-w-3xl", wide: "max-w-5xl" } as const;

/** Template: the light gray page background and a centred content column for every assessment page. */
export default function AssessmentPageShell({ children, width = "narrow" }: {
    children: ReactNode;
    width?: keyof typeof WIDTHS;
}) {
    return (
        <main className={ui.page}>
            <div className={`mx-auto ${WIDTHS[width]} space-y-6 px-4 py-8 sm:px-6`}>{children}</div>
        </main>
    );
}
