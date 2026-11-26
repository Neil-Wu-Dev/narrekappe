import { useCallback, useEffect, useState } from 'react';

export function useResource(load, interval = 0) {
  const [version, setVersion] = useState(0);
  const [result, setResult] = useState({ data: null, error: null, loading: true });
  const reload = useCallback((clear = false) => {
    if (clear === true) setResult({ data: null, error: null, loading: true });
    setVersion(value => value + 1);
  }, []);

  useEffect(() => {
    const controller = new AbortController();
    let timer;
    async function run() {
      try {
        const data = await load(controller.signal);
        if (!controller.signal.aborted) setResult({ data, error: null, loading: false });
      } catch (error) {
        if (!controller.signal.aborted) setResult({ data: null, error, loading: false });
      }
      if (!controller.signal.aborted && interval) timer = setTimeout(run, interval);
    }
    void run();
    return () => {
      controller.abort();
      clearTimeout(timer);
    };
  }, [load, interval, version]);

  return { ...result, reload };
}

