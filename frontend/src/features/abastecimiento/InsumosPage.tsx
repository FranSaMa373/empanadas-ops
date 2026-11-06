import { useId, useState } from 'react'
import { Outlet, useLocation } from 'react-router'
import { formatDiaDeInstante } from '../../shared/lib/fechas'
import { cn } from '../../shared/lib/cn'
import { mensajeDeError } from '../../shared/lib/errores'
import { direccionDe, type ColumnaOrden, type Orden } from '../../shared/lib/orden'
import { estadoModal } from '../../shared/lib/useCerrarModal'
import { useFiltrosUrl } from '../../shared/lib/useFiltrosUrl'
import { useOrdenUrl } from '../../shared/lib/useOrdenUrl'
import { Alert } from '../../shared/ui/Alert'
import { Button, ButtonLink } from '../../shared/ui/Button'
import { EmptyState } from '../../shared/ui/EmptyState'
import { ErrorState } from '../../shared/ui/ErrorState'
import { Field } from '../../shared/ui/Field'
import { BotonFiltros, OrdenarPor, PanelFiltros, ResumenFiltrado } from '../../shared/ui/Filtros'
import { Insignia } from '../../shared/ui/Insignia'
import { GrillaKpis, Kpi } from '../../shared/ui/Kpi'
import { PageHeader } from '../../shared/ui/PageHeader'
import { Select } from '../../shared/ui/Select'
import { Cargando, Esqueleto } from '../../shared/ui/Skeleton'
import { ItemMovil, ListaMovil } from '../../shared/ui/ListaMovil'
import { Cabecera, CabeceraOrdenable, CabeceraTabla, Celda, Fila, GrupoFilas, Tabla } from '../../shared/ui/Tabla'
import { Tooltip } from '../../shared/ui/Tooltip'
import {
  IconoAlerta,
  IconoAnular,
  IconoEditar,
  IconoEgresar,
  IconoInsumos,
  IconoMas,
  IconoOjo,
  IconoReactivar,
  IconoReloj,
} from '../../shared/ui/icons'
import type { Insumo } from './abastecimientoApi'
import {
  esEstadoInsumos,
  esUnidadBase,
  etiquetaUnidadBase,
  filtrarInsumos,
  ordenarInsumos,
  type CampoOrdenInsumos,
  type FiltrosInsumos,
} from './insumosVista'
import { resumenInsumos } from './comprasVista'
import { useCostosNuevos } from './insumosVistos'
import { PestaniasInsumos } from './MovimientosInsumosPage'
import { useDesactivarInsumo, useInsumos, useReactivarInsumo } from './queries'
import { formatCostoUnitario } from './unidades'
import { cantidadDe, useSaldos } from '../stock/queries'
import { formatStock } from '../stock/stockVista'

const CLAVES_FILTRO = ['q', 'unidad', 'costo', 'estado']

/** Sorted in the browser (see ordenarInsumos); without `orden` in the URL, by name as the API sends them. */
const COLUMNAS_ORDEN: readonly ColumnaOrden<CampoOrdenInsumos>[] = [
  { campo: 'nombre', etiqueta: 'Nombre', desc: 'de la Z a la A', asc: 'de la A a la Z' },
  { campo: 'costo', etiqueta: 'Costo', desc: 'de mayor a menor', asc: 'de menor a mayor' },
  { campo: 'actualizado', etiqueta: 'Actualización', desc: 'más recientes primero', asc: 'más antiguos primero' },
]
const CAMPOS_ORDEN = COLUMNAS_ORDEN.map((c) => c.campo)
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
  const [abierto, setAbierto] = useState(activos > 0)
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
        'Lo podés reactivar desde Filtros, con el estado “Inactivos”.',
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
        actions={
          <>
            <BotonFiltros abierto={abierto} activos={activos} controla={idFiltros} onClick={() => setAbierto((v) => !v)} />
            {nuevoInsumo}
          </>
        }
      />
      <PestaniasInsumos />

      {errorAccion != null && <Alert className="mb-4">{mensajeDeError(errorAccion)}</Alert>}
      {saldos.isError && (
        <div className="mb-4">
          <ErrorState error={saldos.error} title="No se pudo cargar el stock" onRetry={() => void saldos.refetch()} />
        </div>
      )}

      {insumos.isPending ? (
        <Cargando etiqueta="Cargando insumos…">
          <div className="space-y-3">
            <Esqueleto className="h-20 w-full" />
            <Esqueleto className="h-64 w-full" />
          </div>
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

          {abierto && (
            <PanelFiltros id={idFiltros}>
              <Field label="Buscar" placeholder="Nombre del insumo" value={filtros.q} onChange={(e) => fijar('q', e.target.value)} />
              <div className="space-y-1">
                <label htmlFor={`${idFiltros}-unidad`} className="block text-sm font-semibold">
                  Unidad
                </label>
                <Select id={`${idFiltros}-unidad`} value={filtros.unidad} onChange={(e) => fijar('unidad', e.target.value)}>
                  <option value="">Todas</option>
                  {(Object.keys(etiquetaUnidadBase) as Array<keyof typeof etiquetaUnidadBase>).map((u) => (
                    <option key={u} value={u}>
                      {etiquetaUnidadBase[u]}
                    </option>
                  ))}
                </Select>
              </div>
              <div className="space-y-1">
                <label htmlFor={`${idFiltros}-costo`} className="block text-sm font-semibold">
                  Costo
                </label>
                <Select id={`${idFiltros}-costo`} value={filtros.costo} onChange={(e) => fijar('costo', e.target.value)}>
                  <option value="">Todos</option>
                  <option value="con">Con costo</option>
                  <option value="sin">Sin costo</option>
                </Select>
              </div>
              <div className="space-y-1">
                <label htmlFor={`${idFiltros}-estado`} className="block text-sm font-semibold">
                  Estado
                </label>
                <Select id={`${idFiltros}-estado`} value={filtros.estado} onChange={(e) => fijar('estado', e.target.value)}>
                  <option value="">Activos</option>
                  <option value="inactivos">Inactivos</option>
                  <option value="todos">Todos</option>
                </Select>
              </div>
              <OrdenarPor id={`${idFiltros}-orden`} columnas={COLUMNAS_ORDEN} orden={orden} onCambiar={fijarOrden} />
            </PanelFiltros>
          )}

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
              Los insumos desactivados no se ofrecen al cargar compras. Los ves en Filtros, con el estado “Inactivos”,
              y desde ahí los podés reactivar.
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

type Acciones = {
  search: string
  /** The supply being deactivated or reactivated right now. */
  ocupadoId: number | undefined
  onDesactivar: (insumo: Insumo) => void
  onReactivar: (insumo: Insumo) => void
  /** The supply's balance in its base unit; undefined while the balances load (or failed). */
  stockDe: (insumo: Insumo) => number | undefined
}

type ListaProps = { lista: Insumo[]; nuevos: Set<number>; acciones: Acciones }

/**
 * Row actions as icon buttons, like Productos: eye "Ver detalles" (the unit lives there), pencil
 * "Editar" (name, unit and the stock count), tray "Egresar" ("gasté X"), then ban "Desactivar"
 * (with confirmation) for active supplies or undo "Reactivar" for inactive ones.
 */
function AccionesInsumo({ insumo, acciones }: { insumo: Insumo; acciones: Acciones }) {
  const ocupado = acciones.ocupadoId === insumo.id
  const sinStock = acciones.stockDe(insumo) === 0
  return (
    <div className="flex gap-2 sm:justify-end sm:gap-1.5">
      <Tooltip texto="Ver detalles">
        <ButtonLink
          to={{ pathname: `/insumos/${insumo.id}`, search: acciones.search }}
          state={estadoModal}
          variant="secondary"
          icono
          aria-label={`Ver detalles de ${insumo.nombre}`}
        >
          <IconoOjo className="size-4.5" />
        </ButtonLink>
      </Tooltip>
      <Tooltip texto="Editar">
        <ButtonLink
          to={{ pathname: `/insumos/${insumo.id}/editar`, search: acciones.search }}
          state={estadoModal}
          variant="secondary"
          icono
          aria-label={`Editar insumo ${insumo.nombre}`}
        >
          <IconoEditar className="size-4.5" />
        </ButtonLink>
      </Tooltip>
      {sinStock ? (
        // aria-disabled, not disabled: it keeps focus so the tooltip can explain why.
        <Tooltip texto="Sin stock para egresar">
          <Button variant="secondary" icono aria-disabled aria-label={`Egresar ${insumo.nombre}: no hay stock`}>
            <IconoEgresar className="size-4.5" />
          </Button>
        </Tooltip>
      ) : (
        <Tooltip texto="Egresar">
          <ButtonLink
            to={{ pathname: `/insumos/${insumo.id}/egresar`, search: acciones.search }}
            state={estadoModal}
            variant="secondary"
            icono
            aria-label={`Egresar stock de ${insumo.nombre}`}
          >
            <IconoEgresar className="size-4.5" />
          </ButtonLink>
        </Tooltip>
      )}
      {insumo.activo ? (
        <Tooltip texto={ocupado ? 'Desactivando…' : 'Desactivar'}>
          <Button
            variant="danger-quiet"
            icono
            aria-label={ocupado ? `Desactivando insumo ${insumo.nombre}` : `Desactivar insumo ${insumo.nombre}`}
            onClick={() => acciones.onDesactivar(insumo)}
            disabled={ocupado}
          >
            <IconoAnular className="size-4.5" />
          </Button>
        </Tooltip>
      ) : (
        <Tooltip texto={ocupado ? 'Reactivando…' : 'Reactivar'}>
          <Button
            variant="secondary"
            icono
            aria-label={ocupado ? `Reactivando insumo ${insumo.nombre}` : `Reactivar insumo ${insumo.nombre}`}
            onClick={() => acciones.onReactivar(insumo)}
            disabled={ocupado}
          >
            <IconoReactivar className="size-4.5" />
          </Button>
        </Tooltip>
      )}
    </div>
  )
}

function Inactivo() {
  return <Insignia tono="apagada">Inactivo</Insignia>
}

/** The current cost (right-aligned), its per-g/ml detail and the "changed" cue. */
function CostoInsumo({ insumo, cambio }: { insumo: Insumo; cambio: boolean }) {
  // The API sends null (not undefined) before the first purchase: `== null` covers both.
  const costo = insumo.costoUnitario == null ? null : formatCostoUnitario(insumo.costoUnitario, insumo.unidadBase)
  if (!costo) return <span className="text-soft">Sin costo todavía</span>
  return (
    <>
      <span
        className={cn('dinero inline-block rounded-sm font-semibold whitespace-nowrap', cambio && '-mr-1.5 bg-mark px-1.5')}
      >
        {costo.principal}
      </span>
      {costo.detalle && <span className="dinero block text-xs text-soft">{costo.detalle}</span>}
      {cambio && <span className="block text-xs font-semibold">Cambió desde tu última visita</span>}
    </>
  )
}

/** The balance in kg / l / u; a dash while the balances load or if they failed (the Alert says why). */
function stockTexto(insumo: Insumo, acciones: Acciones): string {
  const cantidad = acciones.stockDe(insumo)
  return cantidad === undefined ? '—' : formatStock(cantidad, insumo.unidadBase)
}

/** The day only; the time is in the supply's details. */
function actualizado(insumo: Insumo): string {
  return insumo.costoActualizadoEn ? formatDiaDeInstante(insumo.costoActualizadoEn) : 'Sin compras'
}

/**
 * "Stock" sits left of "Costo": other data left of money. No "Unidad" column: the stock already
 * says "58 kg" and the unit is in "Ver detalles" (a "Gramos" column next to "58 kg" confused).
 */
type TablaProps = ListaProps & {
  orden: Orden<CampoOrdenInsumos>
  onOrdenar: (campo: CampoOrdenInsumos) => void
}

function TablaInsumos({ lista, nuevos, acciones, orden, onOrdenar }: TablaProps) {
  const ordenable = (campo: CampoOrdenInsumos) => ({
    direccion: direccionDe(orden, campo),
    onOrdenar: () => onOrdenar(campo),
  })
  return (
    <Tabla aria-label="Insumos" soloEscritorio>
      <CabeceraTabla>
        <Fila>
          <CabeceraOrdenable lado="principal" {...ordenable('nombre')}>
            Insumo
          </CabeceraOrdenable>
          <Cabecera>Stock</Cabecera>
          <CabeceraOrdenable {...ordenable('costo')}>Costo</CabeceraOrdenable>
          <CabeceraOrdenable {...ordenable('actualizado')}>Actualización</CabeceraOrdenable>
          <Cabecera>Acciones</Cabecera>
        </Fila>
      </CabeceraTabla>

      {lista.map((insumo) => (
        <GrupoFilas key={insumo.id} className={cn(!insumo.activo && 'bg-page text-soft')}>
          <Fila>
            <Celda etiqueta="Insumo" lado="principal" className="font-semibold sm:whitespace-normal">
              <span className="inline-flex flex-wrap items-center gap-x-2 gap-y-1">
                {insumo.nombre}
                {!insumo.activo && <Inactivo />}
              </span>
            </Celda>
            <Celda etiqueta="Stock" className="dinero">
              {stockTexto(insumo, acciones)}
            </Celda>
            {/* May wrap: "Cambió desde tu última visita" goes under the figure. */}
            <Celda etiqueta="Costo" className="sm:whitespace-normal">
              <CostoInsumo insumo={insumo} cambio={nuevos.has(insumo.id)} />
            </Celda>
            <Celda etiqueta="Actualización" className="dinero text-soft">
              {actualizado(insumo)}
            </Celda>
            <Celda className="py-1">
              <AccionesInsumo insumo={insumo} acciones={acciones} />
            </Celda>
          </Fila>
        </GrupoFilas>
      ))}
    </Tabla>
  )
}

/** Below 640px: name and cost on one line; stock and "actualizado" on the second; then the actions. */
function ListaInsumosMovil({ lista, nuevos, acciones }: ListaProps) {
  return (
    <ListaMovil aria-label="Insumos">
      {lista.map((insumo) => (
        <ItemMovil key={insumo.id} className={cn(!insumo.activo && 'bg-page text-soft')}>
          <div className="flex items-start justify-between gap-3">
            <p className="min-w-0 font-semibold break-words">
              {insumo.nombre} {!insumo.activo && <Inactivo />}
            </p>
            <div className="shrink-0 text-right">
              <CostoInsumo insumo={insumo} cambio={nuevos.has(insumo.id)} />
            </div>
          </div>
          <p className="mt-0.5 text-sm text-soft">
            <span className="dinero">Stock {stockTexto(insumo, acciones)}</span> ·{' '}
            <span className="dinero">
              {insumo.costoActualizadoEn ? `Actualizado ${actualizado(insumo)}` : 'Sin compras'}
            </span>
          </p>
          <div className="mt-2">
            <AccionesInsumo insumo={insumo} acciones={acciones} />
          </div>
        </ItemMovil>
      ))}
    </ListaMovil>
  )
}
