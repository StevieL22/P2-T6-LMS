"use client";

import { useCallback, useEffect, useState } from "react";
import type { M4ApiError } from "@/services/m4Errors";
import { AUTH_CHANGED_EVENT, toM4ApiError } from "@/services/m4Api";

/**
 * Runs an async loader on mount, again when `deps` change, on reload(), and when the
 * signed-in user or demo role changes (so switching role refreshes the screen).
 * Tracks loading / error / data.
 */
export function useAsync<T>(loader: () => Promise<T>, deps: unknown[]) {
  const [data, setData] = useState<T | null>(null);
  const [error, setError] = useState<M4ApiError | null>(null);
  const [loading, setLoading] = useState(true);
  const [version, setVersion] = useState(0);
  const key = JSON.stringify(deps);

  useEffect(() => {
    let cancelled = false;
    loader()
      .then((value) => {
        if (!cancelled) {
          setData(value);
          setError(null);
        }
      })
      .catch((err) => {
        if (!cancelled) setError(toM4ApiError(err));
      })
      .finally(() => {
        if (!cancelled) setLoading(false);
      });
    return () => {
      cancelled = true;
    };
    // The loader is re-created every render; `key` captures what it depends on.
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [key, version]);

  // Signed in as someone else: start again with that user's data.
  useEffect(() => {
    const onAuthChange = () => {
      setData(null);
      setError(null);
      setLoading(true);
      setVersion((v) => v + 1);
    };
    window.addEventListener(AUTH_CHANGED_EVENT, onAuthChange);
    window.addEventListener("storage", onAuthChange);
    return () => {
      window.removeEventListener(AUTH_CHANGED_EVENT, onAuthChange);
      window.removeEventListener("storage", onAuthChange);
    };
  }, []);

  const reload = useCallback(() => setVersion((v) => v + 1), []);
  return { data, error, loading, reload, setData };
}
