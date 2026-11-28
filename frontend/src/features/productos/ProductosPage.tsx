import { useEffect, useId, useRef, useState } from 'react'
import { Outlet, useLocation } from 'react-router'
import { cn } from '../../shared/lib/cn'
import { mensajeDeError } from '../../shared/lib/errores'
import { ordenApi, type ColumnaOrden, type Orden } from '../../shared/lib/orden'
import { estadoModal } from '../../shared/lib/useCerrarModal'
import { useFiltrosUrl } from '../../shared/lib/useFiltrosUrl'
import { useOrdenUrl } from '../../shared/lib/useOrdenUrl'
import { Alert } from '../../shared/ui/Alert'
import { Button, ButtonLink } from '../../shared/ui/Button'
import { EmptyState } from '../../shared/ui/EmptyState'
import { ErrorState } from '../../shared/ui/ErrorState'
import { Field } from '../../shared/ui/Field'
import { BotonFiltros, OrdenarPor, PanelFiltros } from '../../shared/ui/Filtros'
import { PageHeader } from '../../shared/ui/PageHeader'
import { Paginador } from '../../shared/ui/Paginador'
import { Select } from '../../shared/ui/Select'
import { Cargando, Esqueleto } from '../../shared/ui/Skeleton'
import { IconoMas, IconoProductos } from '../../shared/ui/icons'
import { useSaldosDe } from '../stock/queries'
import type { Acciones } from './AccionesProducto'
import { ListaProductosMovil } from './ListaProductosMovil'
import { PestaniasProductos } from './MovimientosProductosPage'
import { OrdenComandaDialogo } from './OrdenComandaDialogo'
import { TAMANIO_PAGINA, type EstadoProductos, type FiltrosProductos, type ProductoResumen } from './productosApi'
import { useDesactivarProducto, useProductos, useReactivarProducto } from './queries'
import { TablaProductos } from './TablaProductos'

/** URL query keys: filters and the page (1-based in the URL, 0-based for the API). */
const CLAVES_FILTRO = ['q', 'estado']
const PAGINA = 'pagina'
const ESPERA_BUSQUEDA_MS = 300

type EstadoFiltro = 'activos' | 'inactivos' | 'todos'

/**
 * Sorted by the server, by name only: the cost is computed on read for each page,
 * so neither it nor the ingredient count can order the whole list.
 */
type CampoOrden = 'nombre'
const COLUMNAS_ORDEN: readonly ColumnaOrden<CampoOrden>[] = [
  { campo: 'nombre', etiqueta: 'Nombre', desc: 'de la Z a la A', asc: 'de la A a la Z' },
]
const CAMPOS_ORDEN = COLUMNAS_ORDEN.map((c) => c.campo)
const ORDEN_POR_DEFECTO: Orden<CampoOrden> = { campo: 'nombre', direccion: 'asc' }

const estadoApi: Record<EstadoFiltro, EstadoProductos> = { activos: 'ACTIVOS', inactivos: 'INACTIVOS', todos: 'TODOS' }

function esEstado(valor: string): valor is EstadoFiltro {
  return valor === 'activos' || valor === 'inactivos' || valor === 'todos'
}

/** "?pagina=2" -> 1; anything that is not a page number -> 0. */
function leerPagina(valor: string): number {
  const numero = Number(valor)
  return Number.isInteger(numero) && numero >= 1 ? numero - 1 : 0
}

export function ProductosPage() {
  const { leer, fijar, limpiar } = useFiltrosUrl()
  const location = useLocation()
  const idFiltros = useId()
  const inicioTabla = useRef<HTMLDivElement>(null)

  const estadoUrl = leer('estado')
  const q = leer('q')
  const estado: EstadoFiltro = esEstado(estadoUrl) ? estadoUrl : 'activos'
  const pagina = leerPagina(leer(PAGINA))
  // A new order starts at page 1.
  const { orden, fijarOrden, ordenarPor } = useOrdenUrl(CAMPOS_ORDEN, ORDEN_POR_DEFECTO, [PAGINA])
  const activos = (q ? 1 : 0) + (estado !== 'activos' ? 1 : 0)
  const [abierto, setAbierto] = useState(activos > 0)
  // Not a route: the dialog only lives on this page (pedidos S13).
  const [ordenComanda, setOrdenComanda] = useState(false)

  // What the person types; it reaches the URL (and the API) only after a short pause.
  const [texto, setTexto] = useState(q)
  const [qVisto, setQVisto] = useState(q)
  if (q !== qVisto) {
    setQVisto(q)
    if (q !== texto.trim()) setTexto(q)
  }
  useEffect(() => {
    const buscado = texto.trim()
    if (buscado === q) return
    const espera = window.setTimeout(() => fijar('q', buscado, [PAGINA]), ESPERA_BUSQUEDA_MS)
    return () => window.clearTimeout(espera)
  }, [texto, q, fijar])

  const filtros: FiltrosProductos = { texto: q || undefined, estado: estadoApi[estado], orden: ordenApi(orden) }
  const productos = useProductos(filtros, pagina)
  const desactivar = useDesactivarProducto()
  const reactivar = useReactivarProducto()
  const datos = productos.data
  // The balances of this page's products, in one call; one per product (0 if it never moved).
  const saldos = useSaldosDe('PRODUCTO', datos?.contenido.map((p) => p.id) ?? [])

  // The page went past the end (e.g. the last product of the last page was deactivated).
  const totalPaginas = datos?.totalPaginas
  useEffect(() => {
    if (totalPaginas != null && totalPaginas > 0 && pagina >= totalPaginas) {
      fijar(PAGINA, totalPaginas > 1 ? String(totalPaginas) : '')
    }
  }, [totalPaginas, pagina, fijar])

  const limpiarFiltros = () => {
    setTexto('')
    limpiar([...CLAVES_FILTRO, PAGINA])
  }
  function cambiarPagina(nueva: number) {
    fijar(PAGINA, nueva > 0 ? String(nueva + 1) : '')
    inicioTabla.current?.scrollIntoView({ block: 'start' })
  }

  function handleDesactivar(producto: ProductoResumen) {
    const ok = window.confirm(
      `¿Desactivar el producto ${producto.nombre}?\n` +
        'No se borra: conserva su receta y lo podés reactivar desde Filtros, con el estado “Inactivos”.',
    )
    if (ok) desactivar.mutate(producto.id)
  }

  const acciones: Acciones = {
    search: location.search,
    ocupadoId: desactivar.isPending ? desactivar.variables : reactivar.isPending ? reactivar.variables : undefined,
    onDesactivar: handleDesactivar,
    onReactivar: (producto) => reactivar.mutate(producto.id),
    // The key carries the page's ids: another page's balances are never read as this page's.
    stockDe: (producto) => saldos.data?.get(producto.id),
  }
  const errorAccion = desactivar.error ?? reactivar.error

  const nuevoProducto = (
    <ButtonLink to={{ pathname: '/productos/nuevo', search: location.search }} state={estadoModal}>
      <IconoMas className="size-4" />
      Nuevo producto
    </ButtonLink>
  )

  return (
    <>
      <PageHeader
        title="Productos"
        description="Cada empanada con su receta. El costo es solo de insumos, con el último precio de cada uno."
        actions={
          <>
            <BotonFiltros abierto={abierto} activos={activos} controla={idFiltros} onClick={() => setAbierto((v) => !v)} />
            <Button variant="secondary" onClick={() => setOrdenComanda(true)}>
              Orden en la comanda
            </Button>
            {nuevoProducto}
          </>
        }
      />
      <PestaniasProductos />

      {errorAccion != null && <Alert className="mb-4">{mensajeDeError(errorAccion)}</Alert>}
      {saldos.isError && (
        <div className="mb-4">
          <ErrorState error={saldos.error} title="No se pudo cargar el stock" onRetry={() => void saldos.refetch()} />
        </div>
      )}

      {abierto && (
        <PanelFiltros id={idFiltros}>
          <Field label="Buscar" placeholder="Nombre del producto" value={texto} onChange={(e) => setTexto(e.target.value)} />
          <div className="space-y-1">
            <label htmlFor={`${idFiltros}-estado`} className="block text-sm font-semibold">
              Estado
            </label>
            <Select
              id={`${idFiltros}-estado`}
              value={estado === 'activos' ? '' : estado}
              onChange={(e) => fijar('estado', e.target.value, [PAGINA])}
            >
              <option value="">Activos</option>
              <option value="inactivos">Inactivos</option>
              <option value="todos">Todos</option>
            </Select>
          </div>
          <OrdenarPor id={`${idFiltros}-orden`} columnas={COLUMNAS_ORDEN} orden={orden} onCambiar={fijarOrden} />
        </PanelFiltros>
      )}

      {productos.isPending ? (
        <Cargando etiqueta="Cargando productos…">
          <Esqueleto className="h-64 w-full" />
        </Cargando>
      ) : productos.isError ? (
        <ErrorState error={productos.error} title="No se pudieron cargar los productos" onRetry={() => void productos.refetch()} />
      ) : datos!.total === 0 && activos === 0 ? (
        <EmptyState title="Todavía no hay productos" icon={<IconoProductos className="size-7" />} action={nuevoProducto}>
          Un producto es una empanada: carne, jamón y queso, humita. Creá el primero y cargale la receta para ver cuánto
          cuesta hacerla.
        </EmptyState>
      ) : datos!.total === 0 ? (
        <EmptyState
          title="Ningún producto coincide con los filtros"
          action={
            <Button variant="secondary" onClick={limpiarFiltros}>
              Limpiar filtros
            </Button>
          }
        >
          Probá con otro nombre u otro estado.
        </EmptyState>
      ) : (
        <div ref={inicioTabla} className="scroll-mt-4">
          <div
            aria-busy={productos.isPlaceholderData}
            className={cn('transition-opacity duration-150', productos.isPlaceholderData && 'opacity-60')}
          >
            <TablaProductos
              lista={datos!.contenido}
              acciones={acciones}
              orden={orden}
              onOrdenar={() => ordenarPor('nombre')}
            />
            <ListaProductosMovil lista={datos!.contenido} acciones={acciones} />
          </div>
          <Paginador
            pagina={datos!.pagina}
            totalPaginas={datos!.totalPaginas}
            tamanio={datos!.tamanio || TAMANIO_PAGINA}
            total={datos!.total}
            unidad={['producto', 'productos']}
            etiqueta="Paginación de productos"
            onCambiar={cambiarPagina}
          />
        </div>
      )}

      {/* /productos/nuevo, /:id, /:id/editar, /:id/receta, /:id/ingresar and /:id/egresar render their dialog here. */}
      <Outlet />
      {ordenComanda && <OrdenComandaDialogo onCerrar={() => setOrdenComanda(false)} />}
    </>
  )
}
