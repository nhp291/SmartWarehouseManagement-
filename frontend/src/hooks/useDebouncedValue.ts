import { useEffect, useState } from 'react'

/**
 * Debounces rapidly changing search text (default 250ms).
 * Clears immediately when value becomes empty so reset/clear feels instant.
 */
export function useDebouncedValue<T>(value: T, delayMs = 250): T {
  const [debounced, setDebounced] = useState<T>(value)

  useEffect(() => {
    if (typeof value === 'string' && value.trim() === '') {
      setDebounced(value)
      return
    }
    const timer = window.setTimeout(() => {
      setDebounced(value)
    }, delayMs)
    return () => window.clearTimeout(timer)
  }, [value, delayMs])

  return debounced
}
