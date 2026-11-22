import { useEffect, useId, useRef, useState } from 'react'
import { Outlet, useLocation } from 'react-router'
import { formatPesos } from '../../shared/lib/dinero'
import { formatFecha } from '../../shared/lib/fechas'
import { mensajeDeError } from '../../shared/lib/errores'
import { cn } from '../../shared/lib/cn'
import { ordenApi, type Orden } from '../../shared/lib/orden'
import { estadoModal } from '../../shared/lib/useCerrarModal'
import { useFiltrosUrl } from '../../shared/lib/useFiltrosUrl'
import { useOrdenUrl } from '../../shared/lib/useOrdenUrl'
import { Alert } from '../../shared/ui/Alert'
import { Button, ButtonLink } from '../../shared/ui/Button'
import { EmptyState } from '../../shared/ui/EmptyState'
import { ErrorState } from '../../shared/ui/ErrorState'
import { BotonFiltros, ResumenFiltradoTotal } from '../../shared/ui/Filtros'
import { PageHeader } from '../../shared/ui/PageHeader'
import { Paginador } from '../../shared/ui/Paginador'
import { Cargando, Esqueleto } from '../../shared/ui/Skeleton'
import { IconoCompras, IconoMas } from '../../shared/ui/icons'
import { TAMANIO_PAGINA, type CompraResumen, type EstadoCompras, type FiltrosCompras } from './abastecimientoApi'
import { COLUMNAS_ORDEN_COMPRAS, type CampoOrdenCompras, type EstadoFiltroCompras } from './comprasVista'
import { FiltrosComprasPanel } from './FiltrosComprasPanel'
import { KpisDeEjemplo } from './KpisCompras'
import { ListaComprasMovil } from './ListaComprasMovil'
import { useAnularCompra, useCompras } from './queries'
import { TablaCompras } from './TablaCompras'
import { AccionPrincipal, BarraHerramientas, CampoBuscar, Segmentado } from '../stock/Herramientas'

/** URL query keys: filters and the page (1-based in the URL, 0-based for the API). */
const CLAVES_FILTRO = ['q', 'desde', 'hasta', 'estado']
const PAGINA = 'pagina'
const ESPERA_BUSQUEDA_MS = 300

const CAMPOS_ORDEN = COLUMNAS_ORDEN_COMPRAS.map((c) => c.campo)
const ORDEN_POR_DEFECTO: Orden<CampoOrdenCompras> = { campo: 'fecha', direccion: 'desc' }

const OPCIONES_ESTADO = [
  { valor: 'vigentes', etiqueta: 'Vigentes' },
  { valor: 'anuladas', etiqueta: 'Anuladas' },
  { valor: 'todas', etiqueta: 'Todas' },
] as const satisfies readonly { valor: EstadoFiltroCompras; etiqueta: string }[]

const estadoApi: Record<EstadoFiltroCompras, EstadoCompras> = { vigentes: 'VIGENTES', anuladas: 'ANULADAS', todas: 'TODAS' }

function esEstado(valor: string): valor is EstadoFiltroCompras {
  return valor === 'vigentes' || valor === 'anuladas' || valor === 'todas'
}

/** "?pagina=2" -> 1; anything that is not a page number -> 0. */
function leerPagina(valor: string): number {
  const numero = Number(valor)
  return Number.isInteger(numero) && numero >= 1 ? numero - 1 : 0
}

export function ComprasPage() {
  const { leer, fijar, limpiar } = useFiltrosUrl()
  const location = useLocation()
  const idFiltros = useId()
  const inicioTabla = useRef<HTMLDivElement>(null)

  const estadoUrl = leer('estado')
  const q = leer('q')
  const desde = leer('desde')
  const hasta = leer('hasta')
  const estado: EstadoFiltroCompras = esEstado(estadoUrl) ? estadoUrl : 'vigentes'
  const pagina = leerPagina(leer(PAGINA))
  // A new order starts at page 1.
  const { orden, fijarOrden, ordenarPor } = useOrdenUrl(CAMPOS_ORDEN, ORDEN_POR_DEFECTO, [PAGINA])

  const activos = (q ? 1 : 0) + (desde ? 1 : 0) + (hasta ? 1 : 0) + (estado !== 'vigentes' ? 1 : 0)
  // Search and status live in the toolbar; the "Filtros" panel keeps the dates (and the phone order).
  const activosPanel = (desde ? 1 : 0) + (hasta ? 1 : 0)
  // Open from the start when the URL already carries dates.
  const [abierto, setAbierto] = useState(activosPanel > 0)

  // What the person types; it reaches the URL (and the API) only after a short pause.
  const [texto, setTexto] = useState(q)
  const [qVisto, setQVisto] = useState(q)
  if (q !== qVisto) {
    // The URL changed from outside (Limpiar filtros, back): follow it.
    setQVisto(q)
    if (q !== texto.trim()) setTexto(q)
  }
  useEffect(() => {
    const buscado = texto.trim()
    if (buscado === q) return
    const espera = window.setTimeout(() => fijar('q', buscado, [PAGINA]), ESPERA_BUSQUEDA_MS)
    return () => window.clearTimeout(espera)
  }, [texto, q, fijar])

  const filtros: FiltrosCompras = {
    texto: q || undefined,
    estado: estadoApi[estado],
    desde: desde || undefined,
    hasta: hasta || undefined,
    orden: ordenApi(orden),
  }
  const compras = useCompras(filtros, pagina)
  const anular = useAnularCompra()
  const datos = compras.data

  // The page went past the end (e.g. the last purchase of the last page was voided): go to the last one.
  const totalPaginas = datos?.totalPaginas
  useEffect(() => {
    if (totalPaginas != null && totalPaginas > 0 && pagina >= totalPaginas) {
      fijar(PAGINA, totalPaginas > 1 ? String(totalPaginas) : '')
    }
  }, [totalPaginas, pagina, fijar])

  /** Any filter change goes back to the first page. */
  const fijarFiltro = (clave: string, valor: string) => fijar(clave, valor, [PAGINA])
  const limpiarFiltros = () => {
    setTexto('')
    limpiar([...CLAVES_FILTRO, PAGINA])
  }
  function cambiarPagina(nueva: number) {
    fijar(PAGINA, nueva > 0 ? String(nueva + 1) : '')
    inicioTabla.current?.scrollIntoView({ block: 'start' })
  }

  function handleAnular(compra: CompraResumen) {
    const ok = window.confirm(
      `¿Anular la compra ${compra.codigoVisible} del ${formatFecha(compra.fecha)} por ${formatPesos(compra.totalCentavos)}?\n` +
        'No se borra: queda registrada como anulada y el costo de sus insumos se recalcula.',
    )
    if (ok) anular.mutate(compra.id)
  }

  const nuevaCompra = (
    <ButtonLink to={{ pathname: '/compras/nueva', search: location.search }} state={estadoModal}>
      <IconoMas className="size-4" />
      Nueva compra
    </ButtonLink>
  )

  // No filters and nothing comes back: there are no current purchases at all.
  const sinCompras = datos != null && datos.total === 0 && activos === 0

  return (
    <>
      <PageHeader
        title="Compras"
        description="Cada ticket cargado, con su total y sus ítems."
      />

      {anular.isError && <Alert className="mb-4">{mensajeDeError(anular.error)}</Alert>}

      {!sinCompras && <KpisDeEjemplo />}

      {/* Always shown: with no current purchases, the status filter still reaches the voided ones. */}
      <BarraHerramientas>
        <CampoBuscar
          etiqueta="Buscar compras"
          placeholder="Proveedor, insumo o CO-12"
          value={texto}
          onChange={(e) => setTexto(e.target.value)}
        />
        <Segmentado
          leyenda="Estado"
          nombre={`${idFiltros}-estado`}
          opciones={OPCIONES_ESTADO}
          valor={estado}
          onCambiar={(valor) => fijarFiltro('estado', valor === 'vigentes' ? '' : valor)}
        />
        <BotonFiltros abierto={abierto} activos={activosPanel} controla={idFiltros} onClick={() => setAbierto((v) => !v)} />
        <AccionPrincipal>{nuevaCompra}</AccionPrincipal>
      </BarraHerramientas>

      {abierto && (
        <FiltrosComprasPanel
          id={idFiltros}
          desde={desde}
          hasta={hasta}
          fijarFiltro={fijarFiltro}
          orden={orden}
          onCambiarOrden={fijarOrden}
        />
      )}

      {compras.isPending ? (
        <Cargando etiqueta="Cargando compras…">
          <Esqueleto className="h-64 w-full" />
        </Cargando>
      ) : compras.isError ? (
        <ErrorState error={compras.error} title="No se pudieron cargar las compras" onRetry={() => void compras.refetch()} />
      ) : sinCompras ? (
        <EmptyState title="Todavía no hay compras cargadas" icon={<IconoCompras className="size-7" />} action={nuevaCompra}>
          Copiá el ticket del mayorista, un ítem por insumo. El costo de cada insumo se actualiza solo. Si anulaste
          alguna, la ves con el estado “Anuladas” o “Todas”.
        </EmptyState>
      ) : datos.total === 0 ? (
        <EmptyState
          title="Ninguna compra coincide con los filtros"
          action={
            <Button variant="secondary" onClick={limpiarFiltros}>
              Limpiar filtros
            </Button>
          }
        >
          Probá con otro texto, otras fechas o el estado “Todas”.
        </EmptyState>
      ) : (
        <div ref={inicioTabla} className="scroll-mt-16">
          {activos > 0 && (
            <ResumenFiltradoTotal total={datos.total} unidad={['compra', 'compras']} onLimpiar={limpiarFiltros} />
          )}
          {/* While the next page or filter loads, the current rows stay (keepPreviousData), dimmed. */}
          <div aria-busy={compras.isPlaceholderData} className={cn('transition-opacity duration-150', compras.isPlaceholderData && 'opacity-60')}>
            <TablaCompras
              lista={datos.contenido}
              orden={orden}
              onOrdenar={ordenarPor}
              anulandoId={anular.isPending ? anular.variables : undefined}
              onAnular={handleAnular}
              search={location.search}
            />
            <ListaComprasMovil
              lista={datos.contenido}
              anulandoId={anular.isPending ? anular.variables : undefined}
              onAnular={handleAnular}
              search={location.search}
            />
          </div>
          <Paginador
            pagina={datos.pagina}
            totalPaginas={datos.totalPaginas}
            tamanio={datos.tamanio || TAMANIO_PAGINA}
            total={datos.total}
            unidad={['compra', 'compras']}
            etiqueta="Paginación de compras"
            onCambiar={cambiarPagina}
          />
        </div>
      )}

      {/* /compras/nueva, /compras/:id and /compras/:id/editar render their dialog here, over the list. */}
      <Outlet />
    </>
  )
}
