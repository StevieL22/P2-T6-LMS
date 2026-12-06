"use client";

interface Option<T extends string> {
    value: T;
    label: string;
}

interface ReviewSegmentedProps<T extends string> {
    label: string;
    options: Option<T>[];
    value: T;
    onChange: (value: T) => void;
}

/** Atom: M1-style segmented toggle (sort order, status filter, View-as). */
export default function ReviewSegmented<T extends string>({ label, options, value, onChange }: ReviewSegmentedProps<T>) {
    return (
        <div role="group" aria-label={label} className="inline-flex rounded-lg border border-[#dfe4ed] bg-[#eef1f7] p-1">
            {options.map((option) => (
                <button
                    key={option.value}
                    type="button"
                    aria-pressed={option.value === value}
                    onClick={() => onChange(option.value)}
                    className={`rounded-md px-3 py-1.5 text-sm font-semibold transition ${option.value === value
                        ? "bg-white text-[#243b73] shadow-sm" : "text-[#6d7688] hover:text-[#243b73]"}`}
                >
                    {option.label}
                </button>
            ))}
        </div>
    );
}
