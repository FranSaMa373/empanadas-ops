import { useId, useState } from 'react'
import { Outlet, useLocation } from 'react-router'
import { mensajeDeError } from '../../shared/lib/errores'
import type { Orden } from '../../shared/lib/orden'
import { estadoModal } from '../../shared/lib/useCerrarModal'
import { useFiltrosUrl } from '../../shared/lib/useFiltrosUrl'
import { useOrdenUrl } from '../../shared/lib/useOrdenUrl'
import { Alert } from '../../shared/ui/Alert'
import { Button, ButtonLink } from '../../shared/ui/Button'
import { EmptyState } from '../../shared/ui/EmptyState'
import { ErrorState } from '../../shared/ui/ErrorState'
import { BotonFiltros, ResumenFiltrado } from '../../shared/ui/Filtros'
import { GrillaKpis, Kpi } from '../../shared/ui/Kpi'
import { PageHeader } from '../../shared/ui/PageHeader'
import { Cargando, Esqueleto } from '../../shared/ui/Skeleton'
import { IconoAlerta, IconoInsumos, IconoMas, IconoReloj } from '../../shared/ui/icons'
import type { Insumo } from './abastecimientoApi'
import type { Acciones } from './AccionesInsumo'
import { FiltrosInsumosPanel } from './FiltrosInsumosPanel'
import {
  COLUMNAS_ORDEN_INSUMOS,
  esEstadoInsumos,
  esUnidadBase,
  filtrarInsumos,
  ordenarInsumos,
  type CampoOrdenInsumos,
  type FiltrosInsumos,
} from './insumosVista'
import { resumenInsumos } from './comprasVista'
import { useCostosNuevos } from './insumosVistos'
import { ListaInsumosMovil } from './ListaInsumosMovil'
import { PestaniasInsumos } from './MovimientosInsumosPage'
import { useDesactivarInsumo, useInsumos, useReactivarInsumo } from './queries'
import { TablaInsumos } from './TablaInsumos'
import { AccionPrincipal, BarraHerramientas, CampoBuscar, Segmentado } from '../stock/Herramientas'
import { cantidadDe, useSaldos } from '../stock/queries'

const CLAVES_FILTRO = ['q', 'unidad', 'costo', 'estado']

const OPCIONES_ESTADO = [
  { valor: '', etiqueta: 'Activos' },
  { valor: 'inactivos', etiqueta: 'Inactivos' },
  { valor: 'todos', etiqueta: 'Todos' },
] as const satisfies readonly { valor: FiltrosInsumos['estado']; etiqueta: string }[]

const CAMPOS_ORDEN = COLUMNAS_ORDEN_INSUMOS.map((c) => c.campo)
const ORDEN_POR_DEFECTO: Orden<CampoOrdenInsumos> = { campo: 'nombre', direccion: 'asc' }

export function InsumosPage() {
  // Every status: the Estado filter, like the others on this screen, is applied here (few rows).
  const insumos = useInsumos('TODOS')
  const desactivar = useDesactivarInsumo()
  const reactivar = useReactivarInsumo()
  // Every supply's balance in one call; a supply that never moved is absent and has 0.
  const saldos = useSaldos('INSUMO')
  const nuevos = useCostosNuevos(insumos.data)
  const { leer, fijar, limpiar } = useFiltrosUrl()
  const location = useLocation()
  const idFiltros = useId()
  // Read once: "last 7 days" is measured from when the screen opened.
  const [ahora] = useState(() => Date.now())
  const { orden, fijarOrden, ordenarPor } = useOrdenUrl(CAMPOS_ORDEN, ORDEN_POR_DEFECTO)

  const unidadUrl = leer('unidad')
  const costoUrl = leer('costo')
  const estadoUrl = leer('estado')
  const filtros: FiltrosInsumos = {
    q: leer('q'),
    unidad: esUnidadBase(unidadUrl) ? unidadUrl : '',
    costo: costoUrl === 'con' || costoUrl === 'sin' ? costoUrl : '',
    estado: esEstadoInsumos(estadoUrl) ? estadoUrl : '',
  }
  const activos = (filtros.q ? 1 : 0) + (filtros.unidad ? 1 : 0) + (filtros.costo ? 1 : 0) + (filtros.estado ? 1 : 0)
  // Search and status live in the toolbar; the "Filtros" panel keeps unit and cost (and the phone order).
  const activosPanel = (filtros.unidad ? 1 : 0) + (filtros.costo ? 1 : 0)
  const [abierto, setAbierto] = useState(activosPanel > 0)
  const limpiarFiltros = () => limpiar(CLAVES_FILTRO)

  const todos = insumos.data ?? []
  const lista = ordenarInsumos(filtrarInsumos(todos, filtros), orden)
  const deEseEstado = filtrarInsumos(todos, { q: '', unidad: '', costo: '', estado: filtros.estado })
  // KPIs speak about the supplies in use, whatever the list shows.
  const resumen = resumenInsumos(
    todos.filter((i) => i.activo),
    ahora,
  )

  function handleDesactivar(insumo: Insumo) {
    const ok = window.confirm(
      `¿Desactivar el insumo ${insumo.nombre}?\n` +
        'No se borra: deja de aparecer al cargar compras y sus compras pasadas quedan como están. ' +
        'Lo podés reactivar desde el filtro “Inactivos”.',
    )
    if (ok) desactivar.mutate(insumo.id)
  }

  const acciones: Acciones = {
    search: location.search,
    ocupadoId: desactivar.isPending ? desactivar.variables : reactivar.isPending ? reactivar.variables : undefined,
    onDesactivar: handleDesactivar,
    onReactivar: (insumo) => reactivar.mutate(insumo.id),
    stockDe: (insumo) => (saldos.data ? cantidadDe(saldos.data, insumo.id) : undefined),
  }
  const errorAccion = desactivar.error ?? reactivar.error

  const nuevoInsumo = (
    <ButtonLink to={{ pathname: '/insumos/nuevo', search: location.search }} state={estadoModal}>
      <IconoMas className="size-4" />
      Nuevo insumo
    </ButtonLink>
  )

  return (
    <>
      <PageHeader
        title="Insumos"
        description="El costo de cada insumo sale de su última compra y se actualiza solo."
      />
      <PestaniasInsumos />

      {errorAccion != null && <Alert className="mb-4">{mensajeDeError(errorAccion)}</Alert>}
      {saldos.isError && (
        <div className="mb-4">
          <ErrorState error={saldos.error} title="No se pudo cargar el stock" onRetry={() => void saldos.refetch()} />
        </div>
      )}

      {/* KPIs only with data; the slot keeps its place so the toolbar below never remounts. */}
      {insumos.isSuccess && todos.length > 0 && (
        <GrillaKpis columnas={3}>
          <Kpi etiqueta="Insumos activos" valor={String(resumen.activos)} icono={<IconoInsumos className="size-4.5" />} />
          <Kpi
            etiqueta="Sin costo cargado"
            valor={String(resumen.sinCosto)}
            icono={<IconoAlerta className="size-4.5" />}
            detalle="Todavía no tienen una compra"
          />
          <Kpi
            etiqueta="Costos actualizados"
            valor={String(resumen.actualizadosSemana)}
            icono={<IconoReloj className="size-4.5" />}
            detalle="En los últimos 7 días"
          />
        </GrillaKpis>
      )}

      {/* Always mounted: visible while loading, on error and with no supplies, and it keeps focus across filter changes. */}
      <BarraHerramientas>
        <CampoBuscar
          etiqueta="Buscar insumo"
          placeholder="Buscar insumo"
          value={filtros.q}
          onChange={(e) => fijar('q', e.target.value)}
        />
        <Segmentado
          leyenda="Estado"
          nombre={`${idFiltros}-estado`}
          opciones={OPCIONES_ESTADO}
          valor={filtros.estado}
          onCambiar={(valor) => fijar('estado', valor)}
        />
        <BotonFiltros abierto={abierto} activos={activosPanel} controla={idFiltros} onClick={() => setAbierto((v) => !v)} />
        <AccionPrincipal>{nuevoInsumo}</AccionPrincipal>
      </BarraHerramientas>

      {abierto && (
        <FiltrosInsumosPanel id={idFiltros} filtros={filtros} fijar={fijar} orden={orden} onCambiarOrden={fijarOrden} />
      )}

      {/* Only the list area changes with the query's state. */}
      {insumos.isPending ? (
        <Cargando etiqueta="Cargando insumos…">
          <Esqueleto className="h-64 w-full" />
        </Cargando>
      ) : insumos.isError ? (
        <ErrorState error={insumos.error} title="No se pudieron cargar los insumos" onRetry={() => void insumos.refetch()} />
      ) : todos.length === 0 ? (
        <EmptyState title="Todavía no hay insumos" icon={<IconoInsumos className="size-7" />} action={nuevoInsumo}>
          Un insumo es algo que comprás para cocinar: harina, queso, aceite. Creá el primero y después cargá una compra para
          ver cuánto cuesta hoy.
        </EmptyState>
      ) : (
        <>
          {activos > 0 && lista.length > 0 && (
            <ResumenFiltrado
              mostrando={lista.length}
              total={deEseEstado.length}
              unidad={['insumo', 'insumos']}
              onLimpiar={limpiarFiltros}
            />
          )}

          {lista.length === 0 && activos === 0 ? (
            // Only inactive supplies exist: the default view (active ones) is empty.
            <EmptyState title="No hay insumos activos" icon={<IconoInsumos className="size-7" />} action={nuevoInsumo}>
              Los insumos desactivados no se ofrecen al cargar compras. Los ves con el filtro “Inactivos”, y desde ahí
              los podés reactivar.
            </EmptyState>
          ) : lista.length === 0 ? (
            <EmptyState
              title="Ningún insumo coincide con los filtros"
              action={
                <Button variant="secondary" onClick={limpiarFiltros}>
                  Limpiar filtros
                </Button>
              }
            >
              Probá con otro nombre, otra unidad, otro estado o quitá el filtro de costo.
            </EmptyState>
          ) : (
            <>
              <TablaInsumos lista={lista} nuevos={nuevos} acciones={acciones} orden={orden} onOrdenar={ordenarPor} />
              <ListaInsumosMovil lista={lista} nuevos={nuevos} acciones={acciones} />
            </>
          )}
        </>
      )}

      {/* /insumos/nuevo, /insumos/:id, /insumos/:id/editar and /insumos/:id/egresar render their dialog here, over the list. */}
      <Outlet />
    </>
  )
}
