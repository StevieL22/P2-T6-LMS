import type { ReactNode } from "react";

import { ui } from "@/styles/assessment-ui";

interface PageHeaderProps {
    title: string;
    subtitle?: ReactNode;
    /** Extra things next to the title (e.g. a status pill). */
    badge?: ReactNode;
    /** Buttons on the right (e.g. "New quiz"). */
    actions?: ReactNode;
}

/** Molecule: page title with a small gray subtitle, like M1's dashboard headers. */
export default function PageHeader({ title, subtitle, badge, actions }: PageHeaderProps) {
    return (
        <header className="flex flex-wrap items-start justify-between gap-4">
            <div className="space-y-1">
                <div className="flex flex-wrap items-center gap-3">
                    <h1 className={ui.title}>{title}</h1>
                    {badge}
                </div>
                {subtitle && <p className={ui.subtitle}>{subtitle}</p>}
            </div>
            {actions && <div className="flex flex-wrap items-center gap-2">{actions}</div>}
        </header>
    );
}
