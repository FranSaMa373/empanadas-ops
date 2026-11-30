import { onlineManager, useIsRestoring, useQueryClient } from '@tanstack/react-query'
import { useCallback, useEffect, useRef, useState } from 'react'
import { ApiError, type Me } from '../../api/client'
import { esFallaDeRed, SinConexionError } from '../../api/conexion'
import { CLAVE_SESION, olvidarDatosGuardados } from '../../app/persistencia'
import { vaciarMovimientos } from '../pedidos/comandas/movimientosPendientes'
import { login, logout, me } from './authApi'

type Estado =
  | { fase: 'cargando' }
  | { fase: 'anonimo' }
  | { fase: 'autenticado'; usuario: Me }
  | { fase: 'error'; mensaje: string }

/**
 * The session. The server always decides (GET /api/me); offline (S4) the user saved by the last
 * answer opens the app with the saved data, and the server is asked again as soon as the
 * connection is back — a 401 then logs out and drops everything saved.
 */
export function useSesion() {
  const queryClient = useQueryClient()
  // The saved cache is read asynchronously: wait for it, or offline there is no saved user yet.
  const restaurando = useIsRestoring()
  const [estado, setEstado] = useState<Estado>({ fase: 'cargando' })
  const sinConfirmar = useRef(false)

  const olvidarTodo = useCallback(async () => {
    queryClient.clear()
    vaciarMovimientos()
    await olvidarDatosGuardados()
  }, [queryClient])

  const cargar = useCallback(async () => {
    try {
      const usuario = await me()
      sinConfirmar.current = false
      queryClient.setQueryData(CLAVE_SESION, usuario)
      setEstado({ fase: 'autenticado', usuario })
    } catch (error) {
      if (error instanceof ApiError && error.status === 401) {
        sinConfirmar.current = false
        setEstado({ fase: 'anonimo' })
        await olvidarTodo()
        return
      }

      const guardado = queryClient.getQueryData<Me>(CLAVE_SESION)
      if (esFallaDeRed(error) && guardado) {
        sinConfirmar.current = true
        setEstado({ fase: 'autenticado', usuario: guardado })
        return
      }

      setEstado({
        fase: 'error',
        mensaje:
          error instanceof SinConexionError
            ? 'Sin conexión, y no hay datos guardados en este equipo. Cuando vuelva, tocá Reintentar.'
            : error instanceof Error
              ? error.message
              : 'No se pudo consultar la sesión.',
      })
    }
  }, [queryClient, olvidarTodo])

  useEffect(() => {
    if (restaurando) return
    // Cargar la sesión es sincronizar con un sistema externo (la API).
    // oxlint-disable-next-line react/set-state-in-effect
    void cargar()
  }, [cargar, restaurando])

  // Opened offline with the saved user: confirm it with the server when the connection is back.
  useEffect(
    () =>
      onlineManager.subscribe((enLinea) => {
        if (enLinea && sinConfirmar.current) void cargar()
      }),
    [cargar],
  )

  const iniciarSesion = useCallback(
    async (email: string, password: string) => {
      await login(email, password)
      const usuario = await me()
      queryClient.setQueryData(CLAVE_SESION, usuario)
      setEstado({ fase: 'autenticado', usuario })
    },
    [queryClient],
  )

  const cerrarSesion = useCallback(async () => {
    await logout()
    setEstado({ fase: 'anonimo' })
    // Another person may log in on the same tablet: drop everything cached and saved for this user.
    await olvidarTodo()
  }, [olvidarTodo])

  const reintentar = useCallback(() => {
    setEstado({ fase: 'cargando' })
    void cargar()
  }, [cargar])

  return { estado, iniciarSesion, cerrarSesion, reintentar }
}
