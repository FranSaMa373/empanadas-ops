import type { ReactNode } from 'react'
import { useLocation, useParams } from 'react-router'
import { formatInstante } from '../../shared/lib/fechas'
import { estadoModal, useCerrarModal } from '../../shared/lib/useCerrarModal'
import { Button, ButtonLink } from '../../shared/ui/Button'
import { CuerpoDialog, Dialog, PieDialog } from '../../shared/ui/Dialog'
import { EmptyState } from '../../shared/ui/EmptyState'
import { ErrorState } from '../../shared/ui/ErrorState'
import { Insignia } from '../../shared/ui/Insignia'
import { Cargando, Esqueleto } from '../../shared/ui/Skeleton'
import { IconoEditar } from '../../shared/ui/icons'
import { cantidadDe, useSaldos } from '../stock/queries'
import { formatStock } from '../stock/stockVista'
import type { Insumo } from './abastecimientoApi'
import { etiquetaUnidadBase } from './insumosVista'
import { useInsumos } from './queries'
import { formatCostoUnitario } from './unidades'

const LISTA = '/insumos'

/**
 * Route /insumos/:id: a supply's details in a dialog over the list. The unit lives here and not
 * in a list column: the list's stock already says "58 kg", and a "Gramos" column next to it read
 * as a contradiction.
 */
export function InsumoDetalleDialogo() {
  const id = Number(useParams().id)
  const cerrar = useCerrarModal(LISTA)
  // The same list the page shows (every status): there is no GET by id, and it is already cached.
  const insumos = useInsumos('TODOS')
  const insumo = insumos.data?.find((i) => i.id === id)
  const saldos = useSaldos('INSUMO')

  return (
    <Dialog titulo={insumo ? insumo.nombre : 'Insumo'} onCerrar={cerrar}>
      {insumos.isPending || saldos.isPending ? (
        <CuerpoDialog>
          <Cargando etiqueta="Cargando insumo…">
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
        <Detalle insumo={insumo} stock={cantidadDe(saldos.data, insumo.id)} onCerrar={cerrar} />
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

function Detalle({ insumo, stock, onCerrar }: { insumo: Insumo; stock: number; onCerrar: () => void }) {
  const location = useLocation()
  // The API sends null (not undefined) before the first purchase: `== null` covers both.
  const costo = insumo.costoUnitario == null ? null : formatCostoUnitario(insumo.costoUnitario, insumo.unidadBase)

  return (
    <>
      <CuerpoDialog>
        <dl className="grid grid-cols-2 gap-x-4 gap-y-3 rounded-control bg-page p-3 sm:gap-x-6">
          <Dato etiqueta="Se mide en">{etiquetaUnidadBase[insumo.unidadBase]}</Dato>
          <Dato etiqueta="Stock">
            <span className="dinero font-semibold">{formatStock(stock, insumo.unidadBase)}</span>
          </Dato>
          <Dato etiqueta="Costo">
            {costo ? (
              <>
                <span className="dinero font-semibold">{costo.principal}</span>
                {costo.detalle && <span className="dinero block text-xs text-soft">{costo.detalle}</span>}
              </>
            ) : (
              <span className="text-soft">Sin costo todavía</span>
            )}
          </Dato>
          <Dato etiqueta="Costo actualizado">
            {insumo.costoActualizadoEn ? (
              <span className="dinero">{formatInstante(insumo.costoActualizadoEn)}</span>
            ) : (
              <span className="text-soft">Sin compras</span>
            )}
          </Dato>
          <Dato etiqueta="Estado">
            {insumo.activo ? <Insignia tono="ok">Activo</Insignia> : <Insignia tono="apagada">Inactivo</Insignia>}
          </Dato>
        </dl>
      </CuerpoDialog>

      <PieDialog>
        <span />
        <div className="flex flex-col-reverse gap-2 sm:flex-row">
          <Button variant="secondary" onClick={onCerrar} data-autofocus>
            Cerrar
          </Button>
          {/* Pushed (not replaced): closing the editor comes back to these details. */}
          <ButtonLink to={{ pathname: `/insumos/${insumo.id}/editar`, search: location.search }} state={estadoModal}>
            <IconoEditar className="size-4" />
            Editar
          </ButtonLink>
        </div>
      </PieDialog>
    </>
  )
}

function Dato({ etiqueta, children }: { etiqueta: string; children: ReactNode }) {
  return (
    <div className="min-w-0">
      <dt className="text-xs font-semibold tracking-wider text-soft uppercase">{etiqueta}</dt>
      <dd className="mt-0.5 break-words">{children}</dd>
    </div>
  )
}
