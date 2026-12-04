"use client";

import { useEffect, useRef, useState } from "react";

import { toApiError } from "@/services/assessment-service";
import type { ApiError } from "@/types/assessment";

interface ResourceState<T> {
    key: string | null;
    data?: T;
    error?: ApiError;
}

/**
 * Loads data for a component and tracks loading / error / data.
 * Whenever `key` changes (e.g. another quiz id, or "View as" switched) it loads again.
 * The result is stored together with the key it belongs to, so "loading" is simply
 * "we have no result for the current key yet" - no stale data from a previous key is shown.
 */
export function useAssessmentResource<T>(key: string, load: () => Promise<T>) {
    const [state, setState] = useState<ResourceState<T>>({ key: null });
    const [reloads, setReloads] = useState(0);
    const loadRef = useRef(load);
    const fullKey = `${key}#${reloads}`;

    useEffect(() => {
        loadRef.current = load;
    });

    useEffect(() => {
        let cancelled = false;
        loadRef.current().then(
            (data) => {
                if (!cancelled) setState({ key: fullKey, data });
            },
            (error: unknown) => {
                if (!cancelled) setState({ key: fullKey, error: toApiError(error) });
            },
        );
        return () => {
            cancelled = true;
        };
    }, [fullKey]);

    const ready = state.key === fullKey;
    return {
        loading: !ready,
        data: ready ? state.data : undefined,
        error: ready ? state.error : undefined,
        reload: () => setReloads((count) => count + 1),
        /** Replace the data after a successful change (e.g. the quiz returned by "publish"). */
        setData: (data: T) => setState({ key: fullKey, data }),
    };
}
