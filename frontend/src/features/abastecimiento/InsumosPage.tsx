import { useId, useState } from 'react'
import { Outlet, useLocation } from 'react-router'
import { formatInstante } from '../../shared/lib/fechas'
import { cn } from '../../shared/lib/cn'
import { estadoModal } from '../../shared/lib/useCerrarModal'
import { useFiltrosUrl } from '../../shared/lib/useFiltrosUrl'
import { Button, ButtonLink } from '../../shared/ui/Button'
import { EmptyState } from '../../shared/ui/EmptyState'
import { ErrorState } from '../../shared/ui/ErrorState'
import { Field } from '../../shared/ui/Field'
import { BotonFiltros, PanelFiltros, ResumenFiltrado } from '../../shared/ui/Filtros'
import { GrillaKpis, Kpi } from '../../shared/ui/Kpi'
import { PageHeader } from '../../shared/ui/PageHeader'
import { Select } from '../../shared/ui/Select'
import { Cargando, Esqueleto } from '../../shared/ui/Skeleton'
import { Cabecera, CabeceraTabla, Celda, Fila, GrupoFilas, Tabla } from '../../shared/ui/Tabla'
import { IconoAlerta, IconoInsumos, IconoMas, IconoReloj } from '../../shared/ui/icons'
import type { Insumo } from './abastecimientoApi'
import { esUnidadBase, etiquetaUnidadBase, filtrarInsumos, type FiltrosInsumos } from './insumosVista'
import { resumenInsumos } from './comprasVista'
import { useCostosNuevos } from './insumosVistos'
import { useInsumos } from './queries'
import { formatCostoUnitario } from './unidades'

const CLAVES_FILTRO = ['q', 'unidad', 'costo']

export function InsumosPage() {
  const insumos = useInsumos()
  const nuevos = useCostosNuevos(insumos.data)
  const { leer, fijar, limpiar } = useFiltrosUrl()
  const location = useLocation()
  const idFiltros = useId()
  // Read once: "last 7 days" is measured from when the screen opened.
  const [ahora] = useState(() => Date.now())

  const unidadUrl = leer('unidad')
  const costoUrl = leer('costo')
  const filtros: FiltrosInsumos = {
    q: leer('q'),
    unidad: esUnidadBase(unidadUrl) ? unidadUrl : '',
    costo: costoUrl === 'con' || costoUrl === 'sin' ? costoUrl : '',
  }
  const activos = (filtros.q ? 1 : 0) + (filtros.unidad ? 1 : 0) + (filtros.costo ? 1 : 0)
  const [abierto, setAbierto] = useState(activos > 0)
  const limpiarFiltros = () => limpiar(CLAVES_FILTRO)

  const todos = insumos.data ?? []
  const lista = filtrarInsumos(todos, filtros)
  const resumen = resumenInsumos(todos, ahora)

  const nuevoInsumo = (
    <ButtonLink to={{ pathname: '/insumos/nuevo', search: location.search }} state={estadoModal}>
      <IconoMas className="size-5" />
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

      {insumos.isPending ? (
        <Cargando etiqueta="Cargando insumos…">
          <div className="space-y-4">
            <Esqueleto className="h-24 w-full" />
            <Esqueleto className="h-64 w-full" />
          </div>
        </Cargando>
      ) : insumos.isError ? (
        <ErrorState error={insumos.error} title="No se pudieron cargar los insumos" onRetry={() => void insumos.refetch()} />
      ) : todos.length === 0 ? (
        <EmptyState title="Todavía no hay insumos" icon={<IconoInsumos className="size-8" />} action={nuevoInsumo}>
          Un insumo es algo que comprás para cocinar: harina, queso, aceite. Creá el primero y después cargá una compra para
          ver cuánto cuesta hoy.
        </EmptyState>
      ) : (
        <>
          <GrillaKpis columnas={3}>
            <Kpi etiqueta="Insumos activos" valor={String(resumen.activos)} icono={<IconoInsumos className="size-5" />} />
            <Kpi
              etiqueta="Sin costo cargado"
              valor={String(resumen.sinCosto)}
              icono={<IconoAlerta className="size-5" />}
              detalle="Todavía no tienen una compra"
            />
            <Kpi
              etiqueta="Costos actualizados"
              valor={String(resumen.actualizadosSemana)}
              icono={<IconoReloj className="size-5" />}
              detalle="En los últimos 7 días"
            />
          </GrillaKpis>

          {abierto && (
            <PanelFiltros id={idFiltros}>
              <Field label="Buscar" placeholder="Nombre del insumo" value={filtros.q} onChange={(e) => fijar('q', e.target.value)} />
              <div className="space-y-1.5">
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
              <div className="space-y-1.5">
                <label htmlFor={`${idFiltros}-costo`} className="block text-sm font-semibold">
                  Costo
                </label>
                <Select id={`${idFiltros}-costo`} value={filtros.costo} onChange={(e) => fijar('costo', e.target.value)}>
                  <option value="">Todos</option>
                  <option value="con">Con costo</option>
                  <option value="sin">Sin costo</option>
                </Select>
              </div>
            </PanelFiltros>
          )}

          {activos > 0 && lista.length > 0 && (
            <ResumenFiltrado mostrando={lista.length} total={todos.length} unidad={['insumo', 'insumos']} onLimpiar={limpiarFiltros} />
          )}

          {lista.length === 0 ? (
            <EmptyState
              title="Ningún insumo coincide con los filtros"
              action={
                <Button variant="secondary" onClick={limpiarFiltros}>
                  Limpiar filtros
                </Button>
              }
            >
              Probá con otro nombre, otra unidad o quitá el filtro de costo.
            </EmptyState>
          ) : (
            <TablaInsumos lista={lista} nuevos={nuevos} />
          )}
        </>
      )}

      {/* /insumos/nuevo renders its dialog here, over the list. */}
      <Outlet />
    </>
  )
}

/**
 * A "Stock" column will go between "Costo actual" and "Actualizado" once the
 * backend models stock (T3): one <Cabecera> and one <Celda>. Nothing is shown until then.
 */
function TablaInsumos({ lista, nuevos }: { lista: Insumo[]; nuevos: Set<number> }) {
  return (
    <Tabla aria-label="Insumos">
      <CabeceraTabla>
        <Fila>
          <Cabecera>Insumo</Cabecera>
          <Cabecera>Unidad</Cabecera>
          <Cabecera className="text-right">Costo actual</Cabecera>
          <Cabecera>Actualizado</Cabecera>
        </Fila>
      </CabeceraTabla>

      {lista.map((insumo) => {
        // The API sends null (not undefined) before the first purchase: `== null` covers both.
        const costo = insumo.costoUnitario == null ? null : formatCostoUnitario(insumo.costoUnitario, insumo.unidadBase)
        const cambio = nuevos.has(insumo.id)

        return (
          <GrupoFilas key={insumo.id}>
            <Fila>
              <Celda etiqueta="Insumo" className="font-semibold">
                {insumo.nombre}
              </Celda>
              <Celda etiqueta="Unidad">{etiquetaUnidadBase[insumo.unidadBase]}</Celda>
              <Celda etiqueta="Costo actual" className="text-right">
                {costo ? (
                  <>
                    <span className={cn('dinero inline-block rounded-sm px-1.5 font-semibold', cambio && 'bg-mark')}>
                      {costo.principal}
                    </span>
                    {costo.detalle && <span className="dinero block text-xs text-soft">{costo.detalle}</span>}
                    {cambio && <span className="block text-xs font-semibold">Cambió desde tu última visita</span>}
                  </>
                ) : (
                  <span className="text-soft">Sin costo todavía</span>
                )}
              </Celda>
              <Celda etiqueta="Actualizado" className="dinero text-soft">
                {insumo.costoActualizadoEn ? formatInstante(insumo.costoActualizadoEn) : 'Sin compras'}
              </Celda>
            </Fila>
          </GrupoFilas>
        )
      })}
    </Tabla>
  )
}
