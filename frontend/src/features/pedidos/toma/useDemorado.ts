import { useEffect, useState } from 'react'

/**
 * The value after it stopped changing for `ms` (compared by JSON): the live price is asked once
 * the person stops tapping, not at every +1.
 */
export function useDemorado<T>(valor: T, ms: number): T {
  const [demorado, setDemorado] = useState(valor)
  const clave = JSON.stringify(valor)
  useEffect(() => {
    const t = window.setTimeout(() => setDemorado(JSON.parse(clave) as T), ms)
    return () => window.clearTimeout(t)
  }, [clave, ms])
  return demorado
}
