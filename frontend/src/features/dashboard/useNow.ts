import { useEffect, useState } from 'react';

const MINUTE_MS = 60_000;

/** The current moment, updated as each minute begins. */
export function useNow(): Date {
  const [now, setNow] = useState(() => new Date());
  useEffect(() => {
    const id = setTimeout(() => setNow(new Date()), MINUTE_MS - (now.getTime() % MINUTE_MS));
    return () => clearTimeout(id);
  }, [now]);
  return now;
}
