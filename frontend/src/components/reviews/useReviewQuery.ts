"use client";

import { useCallback, useEffect, useState } from "react";

import { toReviewError } from "@/services/review-service";
import type { ReviewError } from "@/services/review-service";

interface QueryState<T> {
    key: string | null;
    data?: T;
    error?: ReviewError;
}

/**
 * Loads data for a review screen. `key` names the request (ids, sort, page...): when it changes the
 * loader runs again. Old data stays visible while reloading, so lists don't flicker after an action.
 */
export function useReviewQuery<T>(key: string, load: () => Promise<T>) {
    const [tick, setTick] = useState(0);
    const [state, setState] = useState<QueryState<T>>({ key: null });
    const requestKey = `${key}#${tick}`;

    useEffect(() => {
        let cancelled = false;
        load().then(
            (data) => { if (!cancelled) setState({ key: requestKey, data }); },
            (error: unknown) => { if (!cancelled) setState({ key: requestKey, error: toReviewError(error) }); },
        );
        return () => { cancelled = true; };
        // the key identifies everything the loader depends on
        // eslint-disable-next-line react-hooks/exhaustive-deps
    }, [requestKey]);

    const current = state.key === requestKey;
    const reload = useCallback(() => setTick((t) => t + 1), []);
    return {
        data: state.error && current ? undefined : state.data,
        error: current ? state.error : undefined,
        loading: !current,
        reload,
    };
}
