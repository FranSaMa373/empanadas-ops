import { LoginPage } from '../features/auth/LoginPage'
import { useSesion } from '../features/auth/useSesion'
import { Button } from '../shared/ui/Button'
import { Cargando, Esqueleto } from '../shared/ui/Skeleton'
import { IconoAlerta, IconoReintentar } from '../shared/ui/icons'
import { AppRoutes } from './AppRoutes'
import { queryClient } from './queryClient'

export default function App() {
  const { estado, iniciarSesion, cerrarSesion, reintentar } = useSesion()

  async function salir() {
    await cerrarSesion()
    // Another person may log in on the same tablet: drop everything cached for this user.
    queryClient.clear()
  }

  if (estado.fase === 'cargando') {
    return (
      <main className="min-h-dvh lg:pl-64">
        <div className="fixed inset-y-0 left-0 hidden w-64 bg-rail lg:block" aria-hidden="true" />
        <Cargando etiqueta="Cargando…">
          <div className="mx-auto max-w-[72rem] space-y-4 px-4 py-8 sm:px-6 lg:px-10 lg:py-10">
            <Esqueleto className="h-9 w-48" />
            <Esqueleto className="h-5 w-full max-w-prose" />
            <Esqueleto className="h-40 w-full" />
          </div>
        </Cargando>
      </main>
    )
  }

  if (estado.fase === 'error') {
    return (
      <main className="grid min-h-dvh place-items-center p-4 sm:p-6">
        <div className="w-full max-w-md overflow-hidden rounded-slip border border-rule bg-sheet shadow-slip">
          <div className="bg-rail px-6 py-4 text-rail-ink">
            <p className="cifra text-2xl font-bold">Empanadas Ops</p>
          </div>
          <div className="space-y-4 p-6">
            <div className="flex items-center gap-3 text-danger">
              <IconoAlerta />
              <h1 className="text-xl font-bold">No se pudo conectar</h1>
            </div>
            <p className="text-base text-soft">{estado.mensaje}</p>
            <Button className="w-full" onClick={reintentar}>
              <IconoReintentar />
              Reintentar
            </Button>
          </div>
        </div>
      </main>
    )
  }

  if (estado.fase === 'anonimo') {
    return <LoginPage onLogin={iniciarSesion} />
  }

  return <AppRoutes usuario={estado.usuario} onLogout={salir} />
}
