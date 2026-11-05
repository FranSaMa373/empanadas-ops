import { useEffect, useId, useRef, useState } from 'react'
import { Outlet, useLocation } from 'react-router'
import { formatPesos } from '../../shared/lib/dinero'
import { formatFecha } from '../../shared/lib/fechas'
import { mensajeDeError } from '../../shared/lib/errores'
import { cn } from '../../shared/lib/cn'
import { direccionDe, ordenApi, type ColumnaOrden, type Orden } from '../../shared/lib/orden'
import { estadoModal } from '../../shared/lib/useCerrarModal'
import { useFiltrosUrl } from '../../shared/lib/useFiltrosUrl'
import { useOrdenUrl } from '../../shared/lib/useOrdenUrl'
import { Alert } from '../../shared/ui/Alert'
import { Button, ButtonLink } from '../../shared/ui/Button'
import { EmptyState } from '../../shared/ui/EmptyState'
import { ErrorState } from '../../shared/ui/ErrorState'
import { Field } from '../../shared/ui/Field'
import { BotonFiltros, OrdenarPor, PanelFiltros, ResumenFiltradoTotal } from '../../shared/ui/Filtros'
import { Insignia } from '../../shared/ui/Insignia'
import { Kpi, GrillaKpis } from '../../shared/ui/Kpi'
import { PageHeader } from '../../shared/ui/PageHeader'
import { Paginador } from '../../shared/ui/Paginador'
import { Select } from '../../shared/ui/Select'
import { Cargando, Esqueleto } from '../../shared/ui/Skeleton'
import { ItemMovil, ListaMovil } from '../../shared/ui/ListaMovil'
import { Cabecera, CabeceraOrdenable, CabeceraTabla, Celda, Fila, GrupoFilas, Tabla } from '../../shared/ui/Tabla'
import { Tooltip } from '../../shared/ui/Tooltip'
import {
  IconoAnular,
  IconoBaja,
  IconoCalendario,
  IconoCompras,
  IconoEditar,
  IconoMas,
  IconoMoneda,
  IconoOjo,
  IconoPersonas,
  IconoSube,
} from '../../shared/ui/icons'
import { ejemploKpisCompras } from '../inicio/datosDeEjemplo'
import { TAMANIO_PAGINA, type CompraResumen, type EstadoCompras, type FiltrosCompras } from './abastecimientoApi'
import { formatCantidadItems } from './comprasVista'
import { useAnularCompra, useCompras } from './queries'

/** URL query keys: filters and the page (1-based in the URL, 0-based for the API). */
const CLAVES_FILTRO = ['q', 'desde', 'hasta', 'estado']
const PAGINA = 'pagina'
const ESPERA_BUSQUEDA_MS = 300
const porcentaje = new Intl.NumberFormat('es-AR', { maximumFractionDigits: 1, signDisplay: 'exceptZero' })

type EstadoFiltro = 'vigentes' | 'anuladas' | 'todas'

/** Sorted by the server (the list is paginated); without `orden` in the URL, newest first as always. */
type CampoOrden = 'fecha' | 'codigo' | 'proveedor' | 'total'
const COLUMNAS_ORDEN: readonly ColumnaOrden<CampoOrden>[] = [
  { campo: 'fecha', etiqueta: 'Fecha', desc: 'más nuevas primero', asc: 'más viejas primero' },
  { campo: 'codigo', etiqueta: 'Código', desc: 'de mayor a menor', asc: 'de menor a mayor' },
  { campo: 'proveedor', etiqueta: 'Proveedor', desc: 'de la Z a la A', asc: 'de la A a la Z' },
  { campo: 'total', etiqueta: 'Total', desc: 'de mayor a menor', asc: 'de menor a mayor' },
]
const CAMPOS_ORDEN = COLUMNAS_ORDEN.map((c) => c.campo)
const ORDEN_POR_DEFECTO: Orden<CampoOrden> = { campo: 'fecha', direccion: 'desc' }

const estadoApi: Record<EstadoFiltro, EstadoCompras> = { vigentes: 'VIGENTES', anuladas: 'ANULADAS', todas: 'TODAS' }

function esEstado(valor: string): valor is EstadoFiltro {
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
  const estado: EstadoFiltro = esEstado(estadoUrl) ? estadoUrl : 'vigentes'
  const pagina = leerPagina(leer(PAGINA))
  // A new order starts at page 1.
  const { orden, fijarOrden, ordenarPor } = useOrdenUrl(CAMPOS_ORDEN, ORDEN_POR_DEFECTO, [PAGINA])

  const activos = (q ? 1 : 0) + (desde ? 1 : 0) + (hasta ? 1 : 0) + (estado !== 'vigentes' ? 1 : 0)
  // Open from the start when the URL already carries filters.
  const [abierto, setAbierto] = useState(activos > 0)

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
        actions={
          <>
            <BotonFiltros abierto={abierto} activos={activos} controla={idFiltros} onClick={() => setAbierto((v) => !v)} />
            {nuevaCompra}
          </>
        }
      />

      {anular.isError && <Alert className="mb-4">{mensajeDeError(anular.error)}</Alert>}

      {!sinCompras && <KpisDeEjemplo />}

      {abierto && (
        <PanelFiltros id={idFiltros}>
          <Field
            label="Buscar"
            placeholder="Proveedor, insumo o código (CO-12)"
            type="search"
            value={texto}
            onChange={(e) => setTexto(e.target.value)}
          />
          <Field
            label="Desde"
            type="date"
            value={desde}
            max={hasta || undefined}
            onChange={(e) => fijarFiltro('desde', e.target.value)}
          />
          <Field
            label="Hasta"
            type="date"
            value={hasta}
            min={desde || undefined}
            onChange={(e) => fijarFiltro('hasta', e.target.value)}
          />
          <div className="space-y-1">
            <label htmlFor={`${idFiltros}-estado`} className="block text-sm font-semibold">
              Estado
            </label>
            <Select
              id={`${idFiltros}-estado`}
              value={estado}
              onChange={(e) => fijarFiltro('estado', e.target.value === 'vigentes' ? '' : e.target.value)}
            >
              <option value="vigentes">Vigentes</option>
              <option value="anuladas">Anuladas</option>
              <option value="todas">Todas</option>
            </Select>
          </div>
          <OrdenarPor id={`${idFiltros}-orden`} columnas={COLUMNAS_ORDEN} orden={orden} onCambiar={fijarOrden} />
        </PanelFiltros>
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
          alguna, la ves en Filtros, con el estado “Anuladas” o “Todas”.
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

/** TEMPORARY: fixed example figures until the metrics endpoint exists (see datosDeEjemplo.ts). */
function KpisDeEjemplo() {
  const ejemplo = ejemploKpisCompras
  return (
    <GrillaKpis>
      <Kpi
        etiqueta="Gastado este mes"
        valor={formatPesos(ejemplo.gastadoMesCentavos)}
        icono={<IconoMoneda className="size-4.5" />}
        detalle={<Variacion variacion={ejemplo.variacion} />}
        ejemplo
      />
      <Kpi
        etiqueta="Compras este mes"
        valor={String(ejemplo.comprasMes)}
        icono={<IconoCompras className="size-4.5" />}
        detalle="Sin contar las anuladas"
        ejemplo
      />
      <Kpi
        etiqueta="Proveedores este mes"
        valor={String(ejemplo.proveedoresMes)}
        icono={<IconoPersonas className="size-4.5" />}
        detalle="Distintos, según las compras cargadas"
        ejemplo
      />
      <Kpi
        etiqueta="Última compra"
        valor={formatFecha(ejemplo.ultima.fecha)}
        icono={<IconoCalendario className="size-4.5" />}
        detalle={`${formatPesos(ejemplo.ultima.totalCentavos)} · ${ejemplo.ultima.proveedor}`}
        ejemplo
      />
    </GrillaKpis>
  )
}

/** Change vs last month. */
function Variacion({ variacion }: { variacion: number }) {
  const Flecha = variacion < 0 ? IconoBaja : IconoSube
  return (
    <span className="inline-flex items-center gap-1">
      {variacion !== 0 && <Flecha className="size-3.5" />}
      <span className="dinero font-semibold text-ink">{variacion === 0 ? '0 %' : `${porcentaje.format(variacion)} %`}</span>
      vs. mes anterior
    </span>
  )
}

type TablaProps = {
  lista: CompraResumen[]
  anulandoId: number | undefined
  onAnular: (compra: CompraResumen) => void
  search: string
}

/**
 * The three row actions as icon buttons (Ver detalles, Editar, Anular), each
 * with an accessible name that names the purchase and a visible tooltip.
 * Voided purchases only get "Ver detalles". Anular still asks for confirmation.
 */
function AccionesCompra({ compra, anulandoId, onAnular, search }: Omit<TablaProps, 'lista'> & { compra: CompraResumen }) {
  const codigo = compra.codigoVisible
  const anulando = anulandoId === compra.id
  return (
    <div className="flex gap-2 sm:justify-end sm:gap-1.5">
      <Tooltip texto="Ver detalles">
        <ButtonLink
          to={{ pathname: `/compras/${compra.id}`, search }}
          state={estadoModal}
          variant="secondary"
          icono
          aria-label={`Ver detalles de la compra ${codigo}`}
        >
          <IconoOjo className="size-4.5" />
        </ButtonLink>
      </Tooltip>
      {!compra.anulada && (
        <>
          <Tooltip texto="Editar">
            <ButtonLink
              to={{ pathname: `/compras/${compra.id}/editar`, search }}
              state={estadoModal}
              variant="secondary"
              icono
              aria-label={`Editar compra ${codigo}`}
            >
              <IconoEditar className="size-4.5" />
            </ButtonLink>
          </Tooltip>
          <Tooltip texto={anulando ? 'Anulando…' : 'Anular'}>
            <Button
              variant="danger-quiet"
              icono
              aria-label={anulando ? `Anulando compra ${codigo}` : `Anular compra ${codigo}`}
              onClick={() => onAnular(compra)}
              disabled={anulando}
            >
              <IconoAnular className="size-4.5" />
            </Button>
          </Tooltip>
        </>
      )}
    </div>
  )
}

function EstadoCompra({ anulada }: { anulada: boolean }) {
  return anulada ? <Insignia tono="apagada">Anulada</Insignia> : <Insignia tono="ok">Vigente</Insignia>
}

type TablaOrdenableProps = TablaProps & { orden: Orden<CampoOrden>; onOrdenar: (campo: CampoOrden) => void }

function TablaCompras({ lista, orden, onOrdenar, ...acciones }: TablaOrdenableProps) {
  const ordenable = (campo: CampoOrden) => ({ direccion: direccionDe(orden, campo), onOrdenar: () => onOrdenar(campo) })
  return (
    <Tabla aria-label="Compras" soloEscritorio>
      <CabeceraTabla>
        <Fila>
          <CabeceraOrdenable {...ordenable('codigo')}>Código</CabeceraOrdenable>
          <CabeceraOrdenable {...ordenable('fecha')}>Fecha</CabeceraOrdenable>
          <CabeceraOrdenable {...ordenable('proveedor')}>Proveedor</CabeceraOrdenable>
          <Cabecera>Ítems</Cabecera>
          <CabeceraOrdenable className="text-right" {...ordenable('total')}>
            Total
          </CabeceraOrdenable>
          <Cabecera>Estado</Cabecera>
          <Cabecera className="text-right">Acciones</Cabecera>
        </Fila>
      </CabeceraTabla>

      {lista.map((compra) => (
        <GrupoFilas key={compra.id} className={cn(compra.anulada && 'bg-page text-soft')}>
          <Fila>
            <Celda etiqueta="Código" className="dinero font-semibold whitespace-nowrap">
              {compra.codigoVisible}
            </Celda>
            <Celda etiqueta="Fecha" className="dinero whitespace-nowrap">
              {formatFecha(compra.fecha)}
            </Celda>
            <Celda etiqueta="Proveedor" className="break-words">
              {compra.proveedor ?? <span className="text-soft">Sin proveedor</span>}
            </Celda>
            <Celda etiqueta="Ítems" className="dinero whitespace-nowrap text-soft">
              {formatCantidadItems(compra.cantidadItems)}
            </Celda>
            <Celda etiqueta="Total" className="text-right whitespace-nowrap">
              <span className={cn('dinero font-semibold', compra.anulada && 'line-through')}>
                {formatPesos(compra.totalCentavos)}
              </span>
            </Celda>
            <Celda etiqueta="Estado">
              <EstadoCompra anulada={compra.anulada} />
            </Celda>
            <Celda className="py-1 sm:text-right">
              <AccionesCompra compra={compra} {...acciones} />
            </Celda>
          </Fila>
        </GrupoFilas>
      ))}
    </Tabla>
  )
}

/**
 * Below 640px: one compact row-card per purchase. Code and fecha with the total
 * on the first line, proveedor · ítems and the status on the second, then the
 * three icon actions (44px).
 */
function ListaComprasMovil({ lista, ...acciones }: TablaProps) {
  return (
    <ListaMovil aria-label="Compras">
      {lista.map((compra) => (
        <ItemMovil key={compra.id} className={cn(compra.anulada && 'bg-page text-soft')}>
          <div className="flex items-baseline justify-between gap-3">
            <p className="dinero min-w-0">
              <span className="font-semibold">{compra.codigoVisible}</span>
              <span className="text-sm text-soft"> · {formatFecha(compra.fecha)}</span>
            </p>
            <p className={cn('dinero shrink-0 text-lg font-semibold', compra.anulada && 'line-through')}>
              {formatPesos(compra.totalCentavos)}
            </p>
          </div>
          <div className="mt-0.5 flex items-center justify-between gap-3">
            <p className="min-w-0 truncate text-sm text-soft">
              {compra.proveedor ?? 'Sin proveedor'} · <span className="dinero">{formatCantidadItems(compra.cantidadItems)}</span>
            </p>
            <EstadoCompra anulada={compra.anulada} />
          </div>
          <div className="mt-2">
            <AccionesCompra compra={compra} {...acciones} />
          </div>
        </ItemMovil>
      ))}
    </ListaMovil>
  )
}
