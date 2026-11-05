import { useEffect, useId, useRef, useState } from 'react'
import type { ReactNode } from 'react'
import { Link } from 'react-router'
import { cn } from '../../shared/lib/cn'
import { formatInstante } from '../../shared/lib/fechas'
import { estadoModal } from '../../shared/lib/useCerrarModal'
import { useFiltrosUrl } from '../../shared/lib/useFiltrosUrl'
import { Button } from '../../shared/ui/Button'
import { EmptyState } from '../../shared/ui/EmptyState'
import { ErrorState } from '../../shared/ui/ErrorState'
import { BotonFiltros, PanelFiltros, ResumenFiltradoTotal } from '../../shared/ui/Filtros'
import { Insignia } from '../../shared/ui/Insignia'
import { ItemMovil, ListaMovil } from '../../shared/ui/ListaMovil'
import { PageHeader } from '../../shared/ui/PageHeader'
import { Paginador } from '../../shared/ui/Paginador'
import { Select } from '../../shared/ui/Select'
import { Cargando, Esqueleto } from '../../shared/ui/Skeleton'
import { Cabecera, CabeceraTabla, Celda, Fila, GrupoFilas, Tabla } from '../../shared/ui/Tabla'
import { useMovimientos } from './queries'
import { TAMANIO_PAGINA, type FiltrosMovimientos, type Movimiento, type TipoItem, type TipoMovimiento } from './stockApi'
import {
  esTipoMovimiento,
  etiquetaTipoMovimiento,
  filtroTipoMovimiento,
  formatStock,
  formatStockConSigno,
  origenDe,
  trazaSolicitada,
} from './stockVista'

/** URL query keys: filters and the page (1-based in the URL, 0-based for the API). */
const CLAVES_FILTRO = ['item', 'movimiento']
const PAGINA = 'pagina'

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
}

/**
 * The stock ledger of one item type: read-only, paginated, filtered by item and movement type
 * (both in the URL, like the other lists). Movements are immutable and their order is the
 * ledger's (newest first, by id): the backend offers no other, so no column sorts.
 */
export function MovimientosStock({ tipo, titulo, descripcion, pestanias, items, nombreItem }: Props) {
  const { leer, fijar, limpiar } = useFiltrosUrl()
  const idFiltros = useId()
  const inicioTabla = useRef<HTMLDivElement>(null)

  const itemId = leerItem(leer('item'))
  const movimientoUrl = leer('movimiento')
  const movimiento = esTipoMovimiento(movimientoUrl) ? movimientoUrl : undefined
  const pagina = leerPagina(leer(PAGINA))
  const activos = (itemId ? 1 : 0) + (movimiento ? 1 : 0)
  const [abierto, setAbierto] = useState(activos > 0)

  const filtros: FiltrosMovimientos = { itemId, movimiento }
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

  return (
    <>
      <PageHeader
        title={titulo}
        description={descripcion}
        actions={
          <BotonFiltros abierto={abierto} activos={activos} controla={idFiltros} onClick={() => setAbierto((v) => !v)} />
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
        <EmptyState title="Todavía no hay movimientos">
          {nombreItem === 'insumo'
            ? 'Cada compra, egreso y ajuste de stock de un insumo queda anotado acá. Para cargar el stock que tenés hoy, editá el insumo y escribí cuánto hay.'
            : 'Cada ingreso, egreso y ajuste de stock de una empanada queda anotado acá. Ingresalas desde la lista de productos.'}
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
          Probá con otro {nombreItem} u otro tipo.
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
            <TablaMovimientos lista={datos!.contenido} nombreItem={nombreItem} />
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
    </>
  )
}

const tonoTipo = { INGRESO: 'ok', EGRESO: 'apagada', AJUSTE: 'aviso' } as const

function TipoMovimientoInsignia({ tipo }: { tipo: TipoMovimiento }) {
  return <Insignia tono={tonoTipo[tipo]}>{etiquetaTipoMovimiento[tipo]}</Insignia>
}

/** The signed quantity and, when the zero floor cut it, what had been asked. */
function CantidadMovimiento({ movimiento }: { movimiento: Movimiento }) {
  const traza = trazaSolicitada(movimiento)
  return (
    <>
      <span className="dinero font-semibold">{formatStockConSigno(movimiento.cantidad, movimiento.unidadBase)}</span>
      {traza && <span className="dinero block text-xs text-soft">({traza})</span>}
    </>
  )
}

/** "Compra CO-12" (a link to the purchase), "Egreso manual" plus its reason on a second line… */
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

/**
 * Columns follow the table rule: the item on the left; then, from the right edge inwards,
 * the type pill (status), the date, and the other data. Read-only: no actions, no sorting.
 */
function TablaMovimientos({ lista, nombreItem }: { lista: Movimiento[]; nombreItem: string }) {
  return (
    <Tabla aria-label="Movimientos de stock" soloEscritorio>
      <CabeceraTabla>
        <Fila>
          <Cabecera lado="principal">{nombreItem === 'insumo' ? 'Insumo' : 'Producto'}</Cabecera>
          <Cabecera>Origen</Cabecera>
          <Cabecera>Usuario</Cabecera>
          <Cabecera>Cantidad</Cabecera>
          <Cabecera>Saldo</Cabecera>
          <Cabecera>Fecha</Cabecera>
          <Cabecera>Tipo</Cabecera>
        </Fila>
      </CabeceraTabla>

      {lista.map((movimiento) => (
        <GrupoFilas key={movimiento.id}>
          <Fila>
            <Celda etiqueta={nombreItem === 'insumo' ? 'Insumo' : 'Producto'} lado="principal" className="font-semibold">
              {movimiento.item}
            </Celda>
            {/* May wrap: a long reason goes under the origin. */}
            <Celda etiqueta="Origen" className="min-w-40 sm:whitespace-normal">
              <OrigenMovimientoTexto movimiento={movimiento} />
            </Celda>
            <Celda etiqueta="Usuario" className="text-soft">
              {movimiento.usuario}
            </Celda>
            <Celda etiqueta="Cantidad" className="sm:whitespace-normal">
              <CantidadMovimiento movimiento={movimiento} />
            </Celda>
            <Celda etiqueta="Saldo" className="dinero">
              {formatStock(movimiento.saldo, movimiento.unidadBase)}
            </Celda>
            <Celda etiqueta="Fecha" className="dinero text-soft">
              {formatInstante(movimiento.fecha)}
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

/** Below 640px: item and signed quantity; type, date and balance; then origin and user. */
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
