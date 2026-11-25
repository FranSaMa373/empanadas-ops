import { useState } from 'react'
import type { FormEvent } from 'react'
import { mensajeDeError } from '../../shared/lib/errores'
import { Alert } from '../../shared/ui/Alert'
import { AccionFila } from '../../shared/ui/AccionFila'
import { Button } from '../../shared/ui/Button'
import { AccionesDialog, CuerpoDialog, Dialog, PieDialog, SoloCerrar } from '../../shared/ui/Dialog'
import { ErrorState } from '../../shared/ui/ErrorState'
import { Cargando, Esqueleto } from '../../shared/ui/Skeleton'
import { IconoBaja, IconoSube } from '../../shared/ui/icons'
import { useDialogo } from '../../shared/ui/useDialogo'
import type { ProductoDeComanda } from './productosApi'
import { useOrdenarComanda, useOrdenComanda } from './queries'

/**
 * "Orden en la comanda" (pedidos S13): the active products in the order they are printed in the
 * comanda, moved with up/down buttons and saved as a whole. Opened from the Productos page.
 */
export function OrdenComandaDialogo({ onCerrar }: { onCerrar: () => void }) {
  return (
    <Dialog
      titulo="Orden en la comanda"
      descripcion="Los productos nuevos van al final."
      onCerrar={onCerrar}
    >
      <Contenido />
    </Dialog>
  )
}

function Contenido() {
  const { cerrar } = useDialogo()
  const comanda = useOrdenComanda()

  if (comanda.isError) {
    return (
      <SoloCerrar onCerrar={cerrar}>
        <ErrorState error={comanda.error} title="No se pudo cargar el orden" onRetry={() => void comanda.refetch()} />
      </SoloCerrar>
    )
  }
  if (!comanda.data) {
    return (
      <CuerpoDialog>
        <Cargando etiqueta="Cargando…">
          <Esqueleto className="h-40 w-full" />
        </Cargando>
      </CuerpoDialog>
    )
  }
  return <OrdenComandaForm productos={comanda.data} />
}

function OrdenComandaForm({ productos }: { productos: readonly ProductoDeComanda[] }) {
  const { marcarSucio, estaSucio, solicitarCierre, cerrar } = useDialogo()
  const ordenar = useOrdenarComanda()
  const [lista, setLista] = useState(productos)

  function mover(indice: number, salto: -1 | 1) {
    const destino = indice + salto
    if (destino < 0 || destino >= lista.length) return
    marcarSucio()
    ordenar.reset()
    const nueva = [...lista]
    ;[nueva[indice], nueva[destino]] = [nueva[destino], nueva[indice]]
    setLista(nueva)
  }

  async function handleSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    if (!estaSucio()) {
      cerrar()
      return
    }
    try {
      await ordenar.mutateAsync(lista.map((p) => p.id))
    } catch {
      return // Rendered below. A 400 usually means a product was created or deactivated meanwhile.
    }
    cerrar()
  }

  return (
    <form onSubmit={handleSubmit} className="flex min-h-0 flex-1 flex-col">
      <CuerpoDialog className="space-y-4">
        {lista.length === 0 ? (
          <p className="text-sm text-soft">Todavía no hay productos activos.</p>
        ) : (
          <ol className="divide-y divide-line border-y border-line">
            {lista.map((producto, indice) => (
              // Keyed by id: the focused button moves along with its product.
              <li key={producto.id} className="flex items-center gap-3 py-1">
                <span className="w-6 text-right font-semibold tabular-nums text-soft">{indice + 1}</span>
                <span className="flex min-w-0 flex-1 items-baseline gap-2">
                  <span className="truncate font-medium">{producto.nombre}</span>
                  {producto.nombreCorto !== producto.nombre && (
                    <span className="shrink-0 text-sm text-soft">
                      <span className="sr-only">en la comanda: </span>
                      {producto.nombreCorto}
                    </span>
                  )}
                </span>
                <AccionFila
                  alinear="fin"
                  pista="Subir"
                  nombre={`Subir ${producto.nombre}`}
                  icono={<IconoSube className="size-4.5" />}
                  disabled={indice === 0}
                  onClick={() => mover(indice, -1)}
                />
                <AccionFila
                  alinear="fin"
                  pista="Bajar"
                  nombre={`Bajar ${producto.nombre}`}
                  icono={<IconoBaja className="size-4.5" />}
                  disabled={indice === lista.length - 1}
                  onClick={() => mover(indice, 1)}
                />
              </li>
            ))}
          </ol>
        )}
        {ordenar.isError && (
          <Alert>
            {mensajeDeError(ordenar.error)} Cerrá y volvé a abrir para ver los productos actuales.
          </Alert>
        )}
      </CuerpoDialog>
      <PieDialog>
        <span />
        <AccionesDialog>
          <Button variant="secondary" onClick={solicitarCierre}>
            Cancelar
          </Button>
          <Button type="submit" disabled={ordenar.isPending}>
            {ordenar.isPending ? 'Guardando…' : 'Guardar'}
          </Button>
        </AccionesDialog>
      </PieDialog>
    </form>
  )
}
