import type { ApiError } from "@/types/assessment";

interface ErrorAlertProps {
    error: ApiError;
    onRetry?: () => void;
}

/** Molecule: shows an ApiError - message, bad fields, and the trace id to quote when reporting it. */
export default function ErrorAlert({ error, onRetry }: ErrorAlertProps) {
    return (
        <div role="alert" className="space-y-1 rounded-lg bg-[#fee2e2] px-3.5 py-3 text-sm text-[#991b1b]">
            <p className="font-medium">{error.message}</p>
            {error.fieldErrors.length > 0 && (
                <ul className="list-disc pl-5">
                    {error.fieldErrors.map((field) => (
                        <li key={`${field.field}-${field.message}`}>{field.field}: {field.message}</li>
                    ))}
                </ul>
            )}
            {error.traceId && <p className="text-xs opacity-80">Reference: {error.traceId}</p>}
            {onRetry && (
                <button type="button" onClick={onRetry}
                        className="mt-1 rounded-[7px] border border-[#991b1b]/30 bg-white px-3 py-1 font-semibold hover:bg-[#fff0f1]">
                    Try again
                </button>
            )}
        </div>
    );
}
