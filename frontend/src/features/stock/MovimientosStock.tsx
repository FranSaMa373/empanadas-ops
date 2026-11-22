import { useEffect, useId, useRef, useState } from 'react'
import type { ReactNode } from 'react'
import { Outlet, useLocation } from 'react-router'
import { cn } from '../../shared/lib/cn'
import { ordenApi } from '../../shared/lib/orden'
import { estadoModal } from '../../shared/lib/useCerrarModal'
import { useFiltrosUrl } from '../../shared/lib/useFiltrosUrl'
import { useOrdenUrl } from '../../shared/lib/useOrdenUrl'
import { Button, ButtonLink } from '../../shared/ui/Button'
import { EmptyState } from '../../shared/ui/EmptyState'
import { ErrorState } from '../../shared/ui/ErrorState'
import { BotonFiltros, OrdenarPor, PanelFiltros, ResumenFiltradoTotal } from '../../shared/ui/Filtros'
import { PageHeader } from '../../shared/ui/PageHeader'
import { Paginador } from '../../shared/ui/Paginador'
import { Select } from '../../shared/ui/Select'
import { Cargando, Esqueleto } from '../../shared/ui/Skeleton'
import { IconoMas } from '../../shared/ui/icons'
import { CAMPOS_ORDEN, COLUMNAS_ORDEN, ORDEN_POR_DEFECTO } from './ordenMovimientos'
import { useMovimientos } from './queries'
import { TAMANIO_PAGINA, type FiltrosMovimientos, type TipoItem, type TipoMovimiento } from './stockApi'
import { esOrigenDe, esTipoMovimiento, filtroOrigen, filtroTipoMovimiento } from './stockVista'
import { AccionPrincipal, BarraHerramientas, Segmentado } from './Herramientas'
import { ListaMovimientosMovil, TablaMovimientos } from './TablaMovimientos'

/** URL query keys: filters and the page (1-based in the URL, 0-based for the API). */
const CLAVES_FILTRO = ['item', 'movimiento', 'origen']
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

const OPCIONES_TIPO: readonly { valor: TipoMovimiento | ''; etiqueta: string }[] = [
  { valor: '', etiqueta: 'Todos' },
  ...(Object.keys(filtroTipoMovimiento) as TipoMovimiento[]).map((t) => ({ valor: t, etiqueta: filtroTipoMovimiento[t] })),
]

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
  // The type lives in the toolbar; the "Filtros" panel keeps the item and the origin (and the phone order).
  const activosPanel = (itemId ? 1 : 0) + (origen ? 1 : 0)
  const [abierto, setAbierto] = useState(activosPanel > 0)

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
      />
      {pestanias}

      <BarraHerramientas>
        <Segmentado
          leyenda="Tipo"
          nombre={`${idFiltros}-tipo`}
          opciones={OPCIONES_TIPO}
          valor={movimiento ?? ''}
          onCambiar={(valor) => fijar('movimiento', valor, [PAGINA])}
        />
        <BotonFiltros abierto={abierto} activos={activosPanel} controla={idFiltros} onClick={() => setAbierto((v) => !v)} />
        <AccionPrincipal>{nuevoMovimiento}</AccionPrincipal>
      </BarraHerramientas>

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
