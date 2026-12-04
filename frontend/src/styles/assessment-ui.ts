// Tailwind class sets for the Assessment module, copied from M1's design (origin/feature-m1:
// frontend/src/app/globals.css + admin/admin.module.css) so my pages look like the rest of the LMS.
// Only VALUES are copied - nothing is imported from M1's files, so merging can't break either side.
//   primary #243b73 (hover #192d5c) - "Sign in" / "Save Changes"   page background #f4f6fb
//   border #dfe4ed / #e2e8f0   text #20283a   headings #172554   muted #64748b / #6d7688
// Keep every class a complete literal string: Tailwind only generates classes it can read in the source.

export const ui = {
    page: "min-h-screen bg-[#f4f6fb] text-[#20283a]",
    card: "rounded-lg border border-[#e2e8f0] bg-white p-5 shadow-[0_2px_8px_rgb(15_23_42/0.04)]",
    title: "text-[28px] font-bold leading-tight text-[#172554]",
    subtitle: "text-sm text-[#64748b]",
    sectionTitle: "text-lg font-semibold text-[#172554]",
    muted: "text-sm text-[#64748b]",
    link: "font-medium text-[#243b73] underline-offset-2 hover:underline",

    buttonPrimary: "inline-flex items-center justify-center rounded-[7px] bg-[#243b73] px-4 py-2.5 font-semibold "
        + "text-white transition-colors hover:bg-[#192d5c] disabled:cursor-not-allowed disabled:opacity-60",
    buttonSecondary: "inline-flex items-center justify-center rounded-[7px] border border-[#dfe4ed] bg-white px-4 py-2.5 "
        + "font-semibold text-[#334155] transition-colors hover:bg-[#f1f5f9] disabled:cursor-not-allowed disabled:opacity-60",
    buttonDanger: "inline-flex items-center justify-center rounded-[7px] border border-[#c43d4b] bg-white px-4 py-2.5 "
        + "font-semibold text-[#a62e3a] transition-colors hover:bg-[#fff0f1]",
    buttonDangerSolid: "inline-flex items-center justify-center rounded-[7px] bg-[#c43d4b] px-4 py-2.5 font-semibold "
        + "text-white transition-colors hover:bg-[#a62e3a]",

    input: "w-full rounded-[7px] border border-[#dfe4ed] bg-white px-3 py-2 outline-none "
        + "focus:border-[#243b73] focus:shadow-[0_0_0_3px_rgba(36,59,115,0.1)] aria-[invalid=true]:border-[#c43d4b]",
    label: "block text-sm font-semibold text-[#20283a]",
    fieldError: "text-sm text-[#bd3543]",

    table: "w-full border-collapse text-left text-sm",
    th: "whitespace-nowrap bg-[#f8fafc] px-4 py-3 text-xs font-bold uppercase tracking-[0.04em] text-[#64748b]",
    td: "border-b border-[#e2e8f0] px-4 py-3 text-[#334155]",
    row: "hover:bg-[#f8fafc]",

    pill: "inline-block rounded-full px-2.5 py-1 text-xs font-semibold",
    pillGreen: "bg-[#dcfce7] text-[#166534]",
    pillRed: "bg-[#fee2e2] text-[#991b1b]",
    pillGray: "bg-[#f1f5f9] text-[#475569]",
    pillBlue: "bg-[#dbeafe] text-[#1d4ed8]",
    pillAmber: "bg-[#fef3c7] text-[#92400e]",

    success: "rounded-lg bg-[#edf8f0] px-3.5 py-3 text-sm text-[#24663a]",
    notice: "rounded-lg bg-[#fef3c7] px-3.5 py-3 text-sm text-[#92400e]",

    tabs: "inline-grid grid-cols-2 gap-2 rounded-[9px] bg-[#f0f2f7] p-[5px]",
    tab: "rounded-[7px] px-5 py-2 font-semibold text-[#6d7688] transition-colors",
    tabActive: "bg-white text-[#243b73] shadow-[0_2px_6px_rgba(0,0,0,0.07)]",
} as const;
