import { useCallback, useEffect, useState } from 'react'
import { ApiError, type Me } from '../../api/client'
import { login, logout, me } from './authApi'

type Estado =
  | { fase: 'cargando' }
  | { fase: 'anonimo' }
  | { fase: 'autenticado'; usuario: Me }
  | { fase: 'error'; mensaje: string }

export function useSesion() {
  const [estado, setEstado] = useState<Estado>({ fase: 'cargando' })

  const cargar = useCallback(async () => {
    try {
      const usuario = await me()
      setEstado({ fase: 'autenticado', usuario })
    } catch (error) {
      if (error instanceof ApiError && error.status === 401) {
        setEstado({ fase: 'anonimo' })
        return
      }

      setEstado({
        fase: 'error',
        mensaje: error instanceof Error ? error.message : 'No se pudo consultar la sesión.',
      })
    }
  }, [])

  useEffect(() => {
    // Cargar la sesión es sincronizar con un sistema externo (la API).
    // oxlint-disable-next-line react/set-state-in-effect
    void cargar()
  }, [cargar])

  const iniciarSesion = useCallback(async (email: string, password: string) => {
    await login(email, password)
    const usuario = await me()
    setEstado({ fase: 'autenticado', usuario })
  }, [])

  const cerrarSesion = useCallback(async () => {
    await logout()
    setEstado({ fase: 'anonimo' })
  }, [])

  const reintentar = useCallback(() => {
    setEstado({ fase: 'cargando' })
    void cargar()
  }, [cargar])

  return { estado, iniciarSesion, cerrarSesion, reintentar }
}
