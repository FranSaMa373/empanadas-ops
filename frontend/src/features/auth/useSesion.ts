import { onlineManager, useIsRestoring, useQueryClient } from '@tanstack/react-query'
import { useCallback, useEffect, useRef, useState } from 'react'
import { ApiError, type Me } from '../../api/client'
import { esFallaDeRed, SinConexionError } from '../../api/conexion'
import { CLAVE_SESION, olvidarDatosGuardados } from '../../app/persistencia'
import { vaciarMovimientos } from '../pedidos/comandas/movimientosPendientes'
import { login, logout, me } from './authApi'

/** Shown on the login screen after the server closed the session (S2, S4). */
export const AVISO_SESION_CERRADA = 'Tu sesión se cerró. Ingresá de nuevo.'

type Estado =
  | { fase: 'cargando' }
  | { fase: 'anonimo'; aviso?: string }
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

  /*
   * While logged in:
   * - a new session user in the cache (Mi cuenta saved the alias) replaces the shown one at once;
   * - any 401 from a query or a mutation means the server closed this session (deactivated, role or
   *   password changed by an owner, or your own role): log out cleanly and drop what was saved.
   */
  useEffect(() => {
    if (estado.fase !== 'autenticado') return
    let cerrada = false
    const vencida = (error: unknown) => {
      if (cerrada || !(error instanceof ApiError) || error.status !== 401) return
      cerrada = true
      sinConfirmar.current = false
      setEstado({ fase: 'anonimo', aviso: AVISO_SESION_CERRADA })
      void olvidarTodo()
    }
    const sinConsultas = queryClient.getQueryCache().subscribe((evento) => {
      if (evento.type !== 'updated') return
      if (evento.action.type === 'error') vencida(evento.action.error)
      const [raiz] = evento.query.queryKey
      if (evento.action.type === 'success' && raiz === CLAVE_SESION[0]) {
        const usuario = evento.query.state.data as Me | undefined
        if (usuario) setEstado((actual) => (actual.fase === 'autenticado' && actual.usuario !== usuario ? { fase: 'autenticado', usuario } : actual))
      }
    })
    const sinMutaciones = queryClient.getMutationCache().subscribe((evento) => {
      if (evento.type === 'updated' && evento.action.type === 'error') vencida(evento.action.error)
    })
    return () => {
      sinConsultas()
      sinMutaciones()
    }
  }, [estado.fase, queryClient, olvidarTodo])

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
