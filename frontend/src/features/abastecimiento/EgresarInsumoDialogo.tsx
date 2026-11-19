import { useState } from 'react'
import type { FormEvent, ReactNode } from 'react'
import { useParams } from 'react-router'
import { mensajeDeError } from '../../shared/lib/errores'
import { useCerrarModal } from '../../shared/lib/useCerrarModal'
import { Alert } from '../../shared/ui/Alert'
import { Button } from '../../shared/ui/Button'
import { CuerpoDialog, Dialog, PieDialog } from '../../shared/ui/Dialog'
import { EmptyState } from '../../shared/ui/EmptyState'
import { ErrorState } from '../../shared/ui/ErrorState'
import { Field } from '../../shared/ui/Field'
import { Cargando, Esqueleto } from '../../shared/ui/Skeleton'
import { useDialogo } from '../../shared/ui/useDialogo'
import { cantidadDe, useEgresarInsumo, useSaldos } from '../stock/queries'
import { formatStock, parseStock } from '../stock/stockVista'
import type { Insumo } from './abastecimientoApi'
import { useInsumos } from './queries'
import { nombreUnidad } from './unidades'

const LISTA = '/insumos'
const MOTIVO_MAXIMO = 200

/** Route /insumos/:id/egresar: "gasté X de queso", over the supplies list. */
export function EgresarInsumoDialogo() {
  const id = Number(useParams().id)
  const cerrar = useCerrarModal(LISTA)
  const insumos = useInsumos('TODOS')
  const insumo = insumos.data?.find((i) => i.id === id)
  const saldos = useSaldos('INSUMO')

  return (
    <Dialog
      titulo={insumo ? `Egresar ${insumo.nombre}` : 'Egresar insumo'}
      descripcion="Lo que se usó, se tiró o se perdió. Queda anotado en Movimientos."
      onCerrar={cerrar}
    >
      {insumos.isPending || saldos.isPending ? (
        <CuerpoDialog>
          <Cargando etiqueta="Cargando…">
            <Esqueleto className="h-32 w-full" />
          </Cargando>
        </CuerpoDialog>
      ) : insumos.isError ? (
        <SoloCerrar onCerrar={cerrar}>
          <ErrorState error={insumos.error} title="No se pudo cargar el insumo" onRetry={() => void insumos.refetch()} />
        </SoloCerrar>
      ) : !insumo ? (
        <SoloCerrar onCerrar={cerrar}>
          <EmptyState title="Ese insumo no existe">Volvé a la lista y elegí otro insumo.</EmptyState>
        </SoloCerrar>
      ) : saldos.isError ? (
        <SoloCerrar onCerrar={cerrar}>
          <ErrorState error={saldos.error} title="No se pudo cargar el stock" onRetry={() => void saldos.refetch()} />
        </SoloCerrar>
      ) : (
        <EgresarInsumoForm insumo={insumo} stock={cantidadDe(saldos.data, insumo.id)} />
      )}
    </Dialog>
  )
}

function SoloCerrar({ onCerrar, children }: { onCerrar: () => void; children: ReactNode }) {
  return (
    <>
      <CuerpoDialog>{children}</CuerpoDialog>
      <PieDialog>
        <span />
        <Button variant="secondary" onClick={onCerrar}>
          Cerrar
        </Button>
      </PieDialog>
    </>
  )
}

/**
 * Quantity in the supply's base unit (the one its recipes use) and an optional reason.
 * Whether the stock covers it is the backend's call: its 409 is shown as is and nothing is saved.
 */
function EgresarInsumoForm({ insumo, stock }: { insumo: Insumo; stock: number }) {
  const { marcarSucio, solicitarCierre, cerrar } = useDialogo()
  const egresar = useEgresarInsumo(insumo.id)
  const [cantidadTexto, setCantidadTexto] = useState('')
  const [motivo, setMotivo] = useState('')
  const [errorCantidad, setErrorCantidad] = useState<string | null>(null)
  const simbolo = nombreUnidad[insumo.unidadBase]

  async function handleSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    const cantidad = parseStock(cantidadTexto)
    if (cantidad == null) {
      setErrorCantidad('Escribí una cantidad mayor a cero, con hasta 4 decimales.')
      return
    }
    try {
      await egresar.mutateAsync({ cantidad, motivo: motivo.trim() || undefined })
      cerrar()
    } catch {
      // Rendered from egresar.error below.
    }
  }

  return (
    <form onSubmit={handleSubmit} className="flex min-h-0 flex-1 flex-col">
      <CuerpoDialog className="space-y-4">
        <p className="text-base">
          Hay <span className="dinero font-semibold">{formatStock(stock, insumo.unidadBase)}</span>.
        </p>
        <Field
          label={`Cantidad (${simbolo})`}
          required
          data-autofocus
          inputMode="decimal"
          autoComplete="off"
          placeholder={insumo.unidadBase === 'UNIDAD' ? 'Ej: 12' : 'Ej: 500'}
          value={cantidadTexto}
          error={errorCantidad ?? undefined}
          onChange={(e) => {
            marcarSucio()
            setErrorCantidad(null)
            setCantidadTexto(e.target.value)
          }}
        />
        <Field
          label="Motivo (opcional)"
          maxLength={MOTIVO_MAXIMO}
          placeholder="Ej: se echó a perder"
          value={motivo}
          onChange={(e) => {
            marcarSucio()
            setMotivo(e.target.value)
          }}
        />
        {egresar.isError && <Alert>{mensajeDeError(egresar.error)}</Alert>}
      </CuerpoDialog>

      <PieDialog>
        <span />
        <div className="flex flex-col-reverse gap-2 sm:flex-row">
          <Button variant="secondary" onClick={solicitarCierre}>
            Cancelar
          </Button>
          <Button type="submit" disabled={egresar.isPending}>
            {egresar.isPending ? 'Egresando…' : 'Egresar'}
          </Button>
        </div>
      </PieDialog>
    </form>
  )
}
