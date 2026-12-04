import type { ApiError } from "@/types/assessment";

interface ErrorAlertProps {
    error: ApiError;
    onRetry?: () => void;
}

/** Molecule: shows an ApiError - message, bad fields, and the trace id to quote when reporting it. */
export default function ErrorAlert({ error, onRetry }: ErrorAlertProps) {
    return (
        <div role="alert" className="space-y-1 rounded border border-red-200 bg-red-50 p-3 text-red-700">
            <p>{error.message}</p>
            {error.fieldErrors.length > 0 && (
                <ul className="list-disc pl-5 text-sm">
                    {error.fieldErrors.map((field) => (
                        <li key={`${field.field}-${field.message}`}>{field.field}: {field.message}</li>
                    ))}
                </ul>
            )}
            {error.traceId && <p className="text-xs text-red-500">Reference: {error.traceId}</p>}
            {onRetry && (
                <button type="button" onClick={onRetry} className="rounded border border-red-300 px-3 py-1 text-sm">
                    Try again
                </button>
            )}
        </div>
    );
}
