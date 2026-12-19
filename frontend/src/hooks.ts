import { useCallback, useEffect, useState } from "react";
import type { ChangeEvent } from "react";

export interface AsyncState<T> {
  data: T | null;
  error: unknown;
  loading: boolean;
  reload: () => Promise<void>;
}

export function useAsync<T>(loader: () => Promise<T>, deps: unknown[]): AsyncState<T> {
  const [data, setData] = useState<T | null>(null);
  const [error, setError] = useState<unknown>(null);
  const [loading, setLoading] = useState(true);
  const [version, setVersion] = useState(0);

  const stableLoader = useCallback(loader, deps);

  useEffect(() => {
    let cancelled = false;
    setLoading(true);
    stableLoader()
      .then((result) => {
        if (!cancelled) {
          setData(result);
          setError(null);
        }
      })
      .catch((failure) => {
        if (!cancelled) {
          setError(failure);
        }
      })
      .finally(() => {
        if (!cancelled) {
          setLoading(false);
        }
      });
    return () => {
      cancelled = true;
    };
  }, [stableLoader, version]);

  const reload = useCallback(async () => setVersion((current) => current + 1), []);
  return { data, error, loading, reload };
}

export function useAction() {
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState<unknown>(null);
  const [done, setDone] = useState<string | null>(null);

  async function run(action: () => Promise<unknown>, successMessage: string): Promise<boolean> {
    setBusy(true);
    setError(null);
    setDone(null);
    try {
      await action();
      setDone(successMessage);
      return true;
    } catch (failure) {
      setError(failure);
      return false;
    } finally {
      setBusy(false);
    }
  }

  return { busy, error, done, run };
}

type FieldElement = HTMLInputElement | HTMLSelectElement | HTMLTextAreaElement;

export function useFields<T extends Record<string, string>>(initial: T) {
  const [values, setValues] = useState<T>(initial);

  function bind(name: keyof T & string) {
    return {
      value: values[name],
      onChange: (event: ChangeEvent<FieldElement>) =>
        setValues((current) => ({ ...current, [name]: event.target.value })),
    };
  }

  return { values, bind, reset: () => setValues(initial), set: setValues };
}
