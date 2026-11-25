import { Link } from 'react-router'
import { formatDiaDeInstante, formatInstante } from '../../shared/lib/fechas'
import { direccionDe, type Orden } from '../../shared/lib/orden'
import { estadoModal } from '../../shared/lib/useCerrarModal'
import { ItemMovil, ListaMovil } from '../../shared/ui/ListaMovil'
import { Tooltip } from '../../shared/ui/Tooltip'
import { Cabecera, CabeceraOrdenable, CabeceraTabla, Celda, Fila, GrupoFilas, Tabla } from '../../shared/ui/Tabla'
import type { CampoOrden } from './ordenMovimientos'
import type { Movimiento, TipoMovimiento } from './stockApi'
import { etiquetaTipoMovimiento, formatCantidadMovimiento, formatStock, origenDe, trazaSolicitada } from './stockVista'

// One page of the ledger as the desktop table (TablaMovimientos) and the phone list
// (ListaMovimientosMovil); MovimientosStock renders both and CSS shows one.

/**
 * The type tints the whole row (S9): an Ingreso light green, an Egreso light red; hover takes the
 * full wash of the same hue so it stays visible. An Ajuste is stored as an Ingreso or an Egreso,
 * so it takes the color of its direction. The pill keeps the word and a dot: never color alone.
 * Ok on ok-wash 5.5:1, danger on danger-wash 4.8:1.
 */
const tonoTipo: Record<TipoMovimiento, { fila: string; pill: string; punto: string }> = {
  INGRESO: { fila: 'bg-ok-wash/50 sm:hover:bg-ok-wash', pill: 'bg-ok-wash text-ok ring-1 ring-ok/20', punto: 'bg-ok' },
  EGRESO: {
    fila: 'bg-danger-wash/50 sm:hover:bg-danger-wash',
    pill: 'bg-danger-wash text-danger ring-1 ring-danger/20',
    punto: 'bg-danger',
  },
}

function TipoMovimientoInsignia({ tipo }: { tipo: TipoMovimiento }) {
  return (
    <span
      className={`inline-flex items-center gap-1.5 rounded-full px-2 py-0.5 text-xs font-semibold whitespace-nowrap ${tonoTipo[tipo].pill}`}
    >
      <span aria-hidden="true" className={`size-1.5 shrink-0 rounded-full ${tonoTipo[tipo].punto}`} />
      {etiquetaTipoMovimiento[tipo]}
    </span>
  )
}

/** The quantity without sign (the type says the direction) and, when the zero floor cut it, what had been asked. */
function CantidadMovimiento({ movimiento }: { movimiento: Movimiento }) {
  const traza = trazaSolicitada(movimiento)
  return (
    <>
      <span className="dinero font-semibold">{formatCantidadMovimiento(movimiento.cantidad, movimiento.unidadBase)}</span>
      {traza && <span className="dinero block text-xs whitespace-normal text-soft">({traza})</span>}
    </>
  )
}

/** "Compra CO-12" (a link to the purchase), "Manual" plus its reason on a second line… */
function OrigenMovimientoTexto({ movimiento }: { movimiento: Movimiento }) {
  const { texto, compra } = origenDe(movimiento)
  return (
    <>
      <span className="whitespace-nowrap">
        {texto}
        {compra && (
          <>
            {' '}
            <Link
              to={`/compras/${compra.id}`}
              state={estadoModal}
              className="font-semibold text-accent underline underline-offset-3"
            >
              {compra.codigo}
            </Link>
          </>
        )}
      </span>
      {movimiento.motivo && <span className="block text-xs break-words text-soft">{movimiento.motivo}</span>}
    </>
  )
}

type TablaProps = {
  lista: Movimiento[]
  nombreItem: string
  orden: Orden<CampoOrden>
  onOrdenar: (campo: CampoOrden) => void
}

/**
 * Columns follow the table rule: the item on the left; then, from the right edge inwards,
 * the type pill (status), the date, and the other data. No row actions: movements are immutable.
 * Every column sorts except the item and the user (names from other modules, see CampoOrden).
 */
export function TablaMovimientos({ lista, nombreItem, orden, onOrdenar }: TablaProps) {
  const ordenable = (campo: CampoOrden) => ({ direccion: direccionDe(orden, campo), onOrdenar: () => onOrdenar(campo) })
  return (
    <Tabla aria-label="Movimientos de stock" soloEscritorio>
      <CabeceraTabla>
        <Fila>
          <Cabecera lado="principal">{nombreItem === 'insumo' ? 'Insumo' : 'Producto'}</Cabecera>
          <CabeceraOrdenable {...ordenable('origen')}>Origen</CabeceraOrdenable>
          <Cabecera>Usuario</Cabecera>
          <CabeceraOrdenable {...ordenable('cantidad')}>Cantidad</CabeceraOrdenable>
          <CabeceraOrdenable {...ordenable('saldo')}>Saldo</CabeceraOrdenable>
          <CabeceraOrdenable {...ordenable('fecha')}>Fecha</CabeceraOrdenable>
          <CabeceraOrdenable {...ordenable('tipo')}>Tipo</CabeceraOrdenable>
        </Fila>
      </CabeceraTabla>

      {lista.map((movimiento) => (
        <GrupoFilas key={movimiento.id}>
          <Fila className={`transition-colors duration-150 ${tonoTipo[movimiento.tipo].fila}`}>
            <Celda etiqueta={nombreItem === 'insumo' ? 'Insumo' : 'Producto'} lado="principal" className="font-semibold sm:whitespace-normal">
              {movimiento.item}
            </Celda>
            {/* May wrap: a long reason goes under the origin. */}
            <Celda etiqueta="Origen" className="min-w-32 sm:whitespace-normal">
              <OrigenMovimientoTexto movimiento={movimiento} />
            </Celda>
            <Celda etiqueta="Usuario" className="text-soft">
              {movimiento.usuario}
            </Celda>
            <Celda etiqueta="Cantidad">
              <CantidadMovimiento movimiento={movimiento} />
            </Celda>
            <Celda etiqueta="Saldo" className="dinero">
              {formatStock(movimiento.saldo, movimiento.unidadBase)}
            </Celda>
            {/* The day only; the time shows on hover or keyboard focus. */}
            <Celda etiqueta="Fecha" className="dinero text-soft">
              <Tooltip alinear="fin" texto={formatInstante(movimiento.fecha)}>
                <span tabIndex={0} className="rounded-sm">
                  {formatDiaDeInstante(movimiento.fecha)}
                </span>
              </Tooltip>
            </Celda>
            <Celda etiqueta="Tipo">
              <TipoMovimientoInsignia tipo={movimiento.tipo} />
            </Celda>
          </Fila>
        </GrupoFilas>
      ))}
    </Tabla>
  )
}

/** Below 640px: item and quantity; type, date and balance; then origin and user. */
export function ListaMovimientosMovil({ lista }: { lista: Movimiento[] }) {
  return (
    <ListaMovil aria-label="Movimientos de stock">
      {lista.map((movimiento) => (
        <ItemMovil
          key={movimiento.id}
          className={`first:rounded-t-panel last:rounded-b-panel ${tonoTipo[movimiento.tipo].fila}`}
        >
          <div className="flex items-start justify-between gap-3">
            <p className="min-w-0 font-semibold break-words">{movimiento.item}</p>
            <div className="shrink-0 text-right">
              <CantidadMovimiento movimiento={movimiento} />
            </div>
          </div>
          <p className="mt-1 flex flex-wrap items-center gap-x-2 gap-y-1 text-sm text-soft">
            <TipoMovimientoInsignia tipo={movimiento.tipo} />
            <span className="dinero">{formatInstante(movimiento.fecha)}</span>
            <span className="dinero">· Saldo {formatStock(movimiento.saldo, movimiento.unidadBase)}</span>
          </p>
          <div className="mt-1 text-sm">
            <OrigenMovimientoTexto movimiento={movimiento} />
            <span className="block text-xs text-soft">{movimiento.usuario}</span>
          </div>
        </ItemMovil>
      ))}
    </ListaMovil>
  )
}
