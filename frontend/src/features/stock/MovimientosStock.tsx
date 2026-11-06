import { useEffect, useId, useRef, useState } from 'react'
import type { ReactNode } from 'react'
import { Link, Outlet, useLocation } from 'react-router'
import { cn } from '../../shared/lib/cn'
import { formatDiaDeInstante, formatInstante } from '../../shared/lib/fechas'
import { direccionDe, ordenApi, type ColumnaOrden, type Orden } from '../../shared/lib/orden'
import { estadoModal } from '../../shared/lib/useCerrarModal'
import { useFiltrosUrl } from '../../shared/lib/useFiltrosUrl'
import { useOrdenUrl } from '../../shared/lib/useOrdenUrl'
import { Button, ButtonLink } from '../../shared/ui/Button'
import { EmptyState } from '../../shared/ui/EmptyState'
import { ErrorState } from '../../shared/ui/ErrorState'
import { BotonFiltros, OrdenarPor, PanelFiltros, ResumenFiltradoTotal } from '../../shared/ui/Filtros'
import { Insignia } from '../../shared/ui/Insignia'
import { ItemMovil, ListaMovil } from '../../shared/ui/ListaMovil'
import { PageHeader } from '../../shared/ui/PageHeader'
import { Paginador } from '../../shared/ui/Paginador'
import { Select } from '../../shared/ui/Select'
import { Tooltip } from '../../shared/ui/Tooltip'
import { Cargando, Esqueleto } from '../../shared/ui/Skeleton'
import { Cabecera, CabeceraOrdenable, CabeceraTabla, Celda, Fila, GrupoFilas, Tabla } from '../../shared/ui/Tabla'
import { IconoMas } from '../../shared/ui/icons'
import { useMovimientos } from './queries'
import { TAMANIO_PAGINA, type FiltrosMovimientos, type Movimiento, type TipoItem, type TipoMovimiento } from './stockApi'
import {
  esOrigenDe,
  esTipoMovimiento,
  etiquetaTipoMovimiento,
  filtroOrigen,
  filtroTipoMovimiento,
  formatCantidadMovimiento,
  formatStock,
  origenDe,
  trazaSolicitada,
} from './stockVista'

/** URL query keys: filters and the page (1-based in the URL, 0-based for the API). */
const CLAVES_FILTRO = ['item', 'movimiento', 'origen']
const PAGINA = 'pagina'

/**
 * Sorted by the server (see OrdenMovimiento). The item and the user are names from other modules,
 * added after the page is read, so the database cannot sort by them: those columns have no arrow.
 */
type CampoOrden = 'fecha' | 'tipo' | 'origen' | 'cantidad' | 'saldo'
const COLUMNAS_ORDEN: readonly ColumnaOrden<CampoOrden>[] = [
  { campo: 'fecha', etiqueta: 'Fecha', desc: 'más nuevos primero', asc: 'más viejos primero' },
  { campo: 'tipo', etiqueta: 'Tipo', desc: 'ingresos primero', asc: 'egresos primero' },
  { campo: 'origen', etiqueta: 'Origen', desc: 'de la Z a la A', asc: 'de la A a la Z' },
  { campo: 'cantidad', etiqueta: 'Cantidad', desc: 'de mayor a menor', asc: 'de menor a mayor' },
  { campo: 'saldo', etiqueta: 'Saldo', desc: 'de mayor a menor', asc: 'de menor a mayor' },
]
const CAMPOS_ORDEN = COLUMNAS_ORDEN.map((c) => c.campo)
const ORDEN_POR_DEFECTO: Orden<CampoOrden> = { campo: 'fecha', direccion: 'desc' }

/** "?pagina=2" -> 1; anything that is not a page number -> 0. */
function leerPagina(valor: string): number {
  const numero = Number(valor)
  return Number.isInteger(numero) && numero >= 1 ? numero - 1 : 0
}

function leerItem(valor: string): number | undefined {
  const numero = Number(valor)
  return valor && Number.isInteger(numero) && numero > 0 ? numero : undefined
}

export type ItemFiltro = { id: number; nombre: string }

type Props = {
  tipo: TipoItem
  titulo: string
  descripcion: string
  /** The section's sub-tabs, rendered under the header. */
  pestanias: ReactNode
  /** What the "Ítem" filter offers (supplies or products, every status: old movements keep their item). */
  items: ItemFiltro[]
  /** "insumo" / "producto": wording of the filter and the empty states. */
  nombreItem: string
  /** The "Nuevo movimiento" dialog route of this tab; it renders in the page's <Outlet />. */
  rutaNuevo: string
}

/**
 * The stock ledger of one item type: paginated, filtered by item, type and origin, sorted by the
 * column headers (all in the URL, like the other lists). Movements are immutable: "Nuevo
 * movimiento" adds new ones, nothing edits or deletes them. Without an order, newest first.
 */
export function MovimientosStock({ tipo, titulo, descripcion, pestanias, items, nombreItem, rutaNuevo }: Props) {
  const { leer, fijar, limpiar } = useFiltrosUrl()
  const location = useLocation()
  const idFiltros = useId()
  const inicioTabla = useRef<HTMLDivElement>(null)
  // A new order starts at page 1.
  const { orden, fijarOrden, ordenarPor } = useOrdenUrl(CAMPOS_ORDEN, ORDEN_POR_DEFECTO, [PAGINA])

  const itemId = leerItem(leer('item'))
  const movimientoUrl = leer('movimiento')
  const movimiento = esTipoMovimiento(movimientoUrl) ? movimientoUrl : undefined
  const origenUrl = leer('origen')
  const origen = esOrigenDe(tipo, origenUrl) ? origenUrl : undefined
  const pagina = leerPagina(leer(PAGINA))
  const activos = (itemId ? 1 : 0) + (movimiento ? 1 : 0) + (origen ? 1 : 0)
  const [abierto, setAbierto] = useState(activos > 0)

  const filtros: FiltrosMovimientos = { itemId, movimiento, origen, orden: ordenApi(orden) }
  const movimientos = useMovimientos(tipo, filtros, pagina)
  const datos = movimientos.data

  // The page went past the end (a typed URL, or a filter that left fewer pages).
  const totalPaginas = datos?.totalPaginas
  useEffect(() => {
    if (totalPaginas != null && totalPaginas > 0 && pagina >= totalPaginas) {
      fijar(PAGINA, totalPaginas > 1 ? String(totalPaginas) : '')
    }
  }, [totalPaginas, pagina, fijar])

  const limpiarFiltros = () => limpiar([...CLAVES_FILTRO, PAGINA])
  function cambiarPagina(nueva: number) {
    fijar(PAGINA, nueva > 0 ? String(nueva + 1) : '')
    inicioTabla.current?.scrollIntoView({ block: 'start' })
  }

  // An item filtered by URL that is not in the list (e.g. still loading) keeps a visible option.
  const opcionesItem = itemId && !items.some((i) => i.id === itemId) ? [...items, { id: itemId, nombre: `#${itemId}` }] : items
  const opcionesOrigen = filtroOrigen[tipo]

  const nuevoMovimiento = (
    <ButtonLink to={{ pathname: rutaNuevo, search: location.search }} state={estadoModal}>
      <IconoMas className="size-4" />
      Nuevo movimiento
    </ButtonLink>
  )

  return (
    <>
      <PageHeader
        title={titulo}
        description={descripcion}
        actions={
          <>
            <BotonFiltros abierto={abierto} activos={activos} controla={idFiltros} onClick={() => setAbierto((v) => !v)} />
            {nuevoMovimiento}
          </>
        }
      />
      {pestanias}

      {abierto && (
        <PanelFiltros id={idFiltros}>
          <div className="space-y-1">
            <label htmlFor={`${idFiltros}-item`} className="block text-sm font-semibold">
              {nombreItem === 'insumo' ? 'Insumo' : 'Producto'}
            </label>
            <Select
              id={`${idFiltros}-item`}
              value={itemId ? String(itemId) : ''}
              onChange={(e) => fijar('item', e.target.value, [PAGINA])}
            >
              <option value="">Todos</option>
              {opcionesItem.map((item) => (
                <option key={item.id} value={item.id}>
                  {item.nombre}
                </option>
              ))}
            </Select>
          </div>
          <div className="space-y-1">
            <label htmlFor={`${idFiltros}-movimiento`} className="block text-sm font-semibold">
              Tipo
            </label>
            <Select
              id={`${idFiltros}-movimiento`}
              value={movimiento ?? ''}
              onChange={(e) => fijar('movimiento', e.target.value, [PAGINA])}
            >
              <option value="">Todos</option>
              {(Object.keys(filtroTipoMovimiento) as TipoMovimiento[]).map((t) => (
                <option key={t} value={t}>
                  {filtroTipoMovimiento[t]}
                </option>
              ))}
            </Select>
          </div>
          <div className="space-y-1">
            <label htmlFor={`${idFiltros}-origen`} className="block text-sm font-semibold">
              Origen
            </label>
            <Select
              id={`${idFiltros}-origen`}
              value={origen ?? ''}
              onChange={(e) => fijar('origen', e.target.value, [PAGINA])}
            >
              <option value="">Todos</option>
              {Object.entries(opcionesOrigen).map(([valor, etiqueta]) => (
                <option key={valor} value={valor}>
                  {etiqueta}
                </option>
              ))}
            </Select>
          </div>
          <OrdenarPor id={`${idFiltros}-orden`} columnas={COLUMNAS_ORDEN} orden={orden} onCambiar={fijarOrden} />
        </PanelFiltros>
      )}

      {movimientos.isPending ? (
        <Cargando etiqueta="Cargando movimientos…">
          <Esqueleto className="h-64 w-full" />
        </Cargando>
      ) : movimientos.isError ? (
        <ErrorState
          error={movimientos.error}
          title="No se pudieron cargar los movimientos"
          onRetry={() => void movimientos.refetch()}
        />
      ) : datos!.total === 0 && activos === 0 ? (
        <EmptyState title="Todavía no hay movimientos" action={nuevoMovimiento}>
          {nombreItem === 'insumo'
            ? 'Cada compra, ingreso, egreso y ajuste de stock de un insumo queda anotado acá. Para cargar el stock que tenés hoy, usá “Nuevo movimiento” con un ajuste.'
            : 'Cada ingreso, egreso y ajuste de stock de una empanada queda anotado acá. Cargalos con “Nuevo movimiento”.'}
        </EmptyState>
      ) : datos!.total === 0 ? (
        <EmptyState
          title="Ningún movimiento coincide con los filtros"
          action={
            <Button variant="secondary" onClick={limpiarFiltros}>
              Limpiar filtros
            </Button>
          }
        >
          Probá con otro {nombreItem}, otro tipo u otro origen.
        </EmptyState>
      ) : (
        <div ref={inicioTabla} className="scroll-mt-4">
          {activos > 0 && (
            <ResumenFiltradoTotal total={datos!.total} unidad={['movimiento', 'movimientos']} onLimpiar={limpiarFiltros} />
          )}
          <div
            aria-busy={movimientos.isPlaceholderData}
            className={cn('transition-opacity duration-150', movimientos.isPlaceholderData && 'opacity-60')}
          >
            <TablaMovimientos lista={datos!.contenido} nombreItem={nombreItem} orden={orden} onOrdenar={ordenarPor} />
            <ListaMovimientosMovil lista={datos!.contenido} />
          </div>
          <Paginador
            pagina={datos!.pagina}
            totalPaginas={datos!.totalPaginas}
            tamanio={datos!.tamanio || TAMANIO_PAGINA}
            total={datos!.total}
            unidad={['movimiento', 'movimientos']}
            etiqueta="Paginación de movimientos"
            onCambiar={cambiarPagina}
          />
        </div>
      )}

      {/* The "Nuevo movimiento" dialog renders here, over the ledger. */}
      <Outlet />
    </>
  )
}

const tonoTipo = { INGRESO: 'ok', EGRESO: 'apagada' } as const

function TipoMovimientoInsignia({ tipo }: { tipo: TipoMovimiento }) {
  return <Insignia tono={tonoTipo[tipo]}>{etiquetaTipoMovimiento[tipo]}</Insignia>
}

/** The quantity without sign (the type says the direction) and, when the zero floor cut it, what had been asked. */
function CantidadMovimiento({ movimiento }: { movimiento: Movimiento }) {
  const traza = trazaSolicitada(movimiento)
  return (
    <>
      <span className="dinero font-semibold">{formatCantidadMovimiento(movimiento.cantidad, movimiento.unidadBase)}</span>
      {traza && <span className="dinero block text-xs text-soft">({traza})</span>}
    </>
  )
}

/** "Compra CO-12" (a link to the purchase), "Manual" plus its reason on a second line… */
function OrigenMovimientoTexto({ movimiento }: { movimiento: Movimiento }) {
  const { texto, compra } = origenDe(movimiento)
  return (
    <>
      <span>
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
function TablaMovimientos({ lista, nombreItem, orden, onOrdenar }: TablaProps) {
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
          <Fila>
            <Celda etiqueta={nombreItem === 'insumo' ? 'Insumo' : 'Producto'} lado="principal" className="font-semibold sm:whitespace-normal">
              {movimiento.item}
            </Celda>
            {/* May wrap: a long reason goes under the origin. */}
            <Celda etiqueta="Origen" className="min-w-32 sm:whitespace-normal">
              <OrigenMovimientoTexto movimiento={movimiento} />
            </Celda>
            <Celda etiqueta="Usuario" className="text-soft sm:whitespace-normal">
              {movimiento.usuario}
            </Celda>
            <Celda etiqueta="Cantidad" className="sm:whitespace-normal">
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
function ListaMovimientosMovil({ lista }: { lista: Movimiento[] }) {
  return (
    <ListaMovil aria-label="Movimientos de stock">
      {lista.map((movimiento) => (
        <ItemMovil key={movimiento.id}>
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
