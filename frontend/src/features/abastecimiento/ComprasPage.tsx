import { useId, useState } from 'react'
import { Outlet, useLocation } from 'react-router'
import { formatPesos } from '../../shared/lib/dinero'
import { formatFecha, hoyIso } from '../../shared/lib/fechas'
import { mensajeDeError } from '../../shared/lib/errores'
import { cn } from '../../shared/lib/cn'
import { estadoModal } from '../../shared/lib/useCerrarModal'
import { useFiltrosUrl } from '../../shared/lib/useFiltrosUrl'
import { Alert } from '../../shared/ui/Alert'
import { Button, ButtonLink } from '../../shared/ui/Button'
import { EmptyState } from '../../shared/ui/EmptyState'
import { ErrorState } from '../../shared/ui/ErrorState'
import { Field } from '../../shared/ui/Field'
import { BotonFiltros, PanelFiltros, ResumenFiltrado } from '../../shared/ui/Filtros'
import { Insignia } from '../../shared/ui/Insignia'
import { Kpi, GrillaKpis } from '../../shared/ui/Kpi'
import { PageHeader } from '../../shared/ui/PageHeader'
import { Select } from '../../shared/ui/Select'
import { Cargando, Esqueleto } from '../../shared/ui/Skeleton'
import { Cabecera, CabeceraTabla, Celda, Fila, GrupoFilas, Tabla } from '../../shared/ui/Tabla'
import {
  IconoAbajo,
  IconoAnular,
  IconoBaja,
  IconoCalendario,
  IconoCompras,
  IconoEditar,
  IconoMas,
  IconoMoneda,
  IconoPersonas,
  IconoSube,
} from '../../shared/ui/icons'
import type { Compra } from './abastecimientoApi'
import {
  comprasVisibles,
  filtrarCompras,
  formatNumero,
  resumenCompras,
  resumenItems,
  type CompraVista,
  type EstadoFiltro,
  type FiltrosCompras,
} from './comprasVista'
import { useAnularCompra, useCompras } from './queries'
import { formatCantidad } from './unidades'

const CLAVES_FILTRO = ['q', 'desde', 'hasta', 'estado']
const porcentaje = new Intl.NumberFormat('es-AR', { maximumFractionDigits: 1, signDisplay: 'exceptZero' })

function esEstado(valor: string): valor is EstadoFiltro {
  return valor === 'vigentes' || valor === 'anuladas' || valor === 'todas'
}

export function ComprasPage() {
  const compras = useCompras()
  const anular = useAnularCompra()
  const { leer, fijar, limpiar } = useFiltrosUrl()
  const location = useLocation()
  const idFiltros = useId()

  const estadoUrl = leer('estado')
  const filtros: FiltrosCompras = {
    q: leer('q'),
    desde: leer('desde'),
    hasta: leer('hasta'),
    estado: esEstado(estadoUrl) ? estadoUrl : 'vigentes',
  }
  const activos =
    (filtros.q ? 1 : 0) + (filtros.desde ? 1 : 0) + (filtros.hasta ? 1 : 0) + (filtros.estado !== 'vigentes' ? 1 : 0)
  // Open from the start when the URL already carries filters.
  const [abierto, setAbierto] = useState(activos > 0)

  function handleAnular({ compra, numero }: CompraVista) {
    const ok = window.confirm(
      `¿Anular la compra N.º ${formatNumero(numero)} del ${formatFecha(compra.fecha)} por ${formatPesos(compra.totalCentavos)}?\n` +
        'No se borra: queda registrada como anulada y el costo de sus insumos se recalcula.',
    )
    if (ok) anular.mutate(compra.id)
  }

  const todas = compras.data ? comprasVisibles(compras.data) : []
  const lista = filtrarCompras(todas, filtros)
  const resumen = resumenCompras(todas, hoyIso().slice(0, 7))
  const limpiarFiltros = () => limpiar(CLAVES_FILTRO)

  const nuevaCompra = (
    <ButtonLink to={{ pathname: '/compras/nueva', search: location.search }} state={estadoModal}>
      <IconoMas className="size-5" />
      Nueva compra
    </ButtonLink>
  )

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

      {compras.isPending ? (
        <Cargando etiqueta="Cargando compras…">
          <div className="space-y-4">
            <Esqueleto className="h-24 w-full" />
            <Esqueleto className="h-64 w-full" />
          </div>
        </Cargando>
      ) : compras.isError ? (
        <ErrorState error={compras.error} title="No se pudieron cargar las compras" onRetry={() => void compras.refetch()} />
      ) : todas.length === 0 ? (
        <EmptyState
          title="Todavía no hay compras cargadas"
          icon={<IconoCompras className="size-8" />}
          action={nuevaCompra}
        >
          Copiá el ticket del mayorista, un ítem por insumo. El costo de cada insumo se actualiza solo.
        </EmptyState>
      ) : (
        <>
          <GrillaKpis>
            <Kpi
              etiqueta="Gastado este mes"
              valor={formatPesos(resumen.gastadoMes)}
              icono={<IconoMoneda className="size-5" />}
              detalle={<Variacion variacion={resumen.variacion} />}
            />
            <Kpi
              etiqueta="Compras este mes"
              valor={String(resumen.comprasMes)}
              icono={<IconoCompras className="size-5" />}
              detalle="Sin contar las anuladas"
            />
            <Kpi
              etiqueta="Proveedores este mes"
              valor={String(resumen.proveedoresMes)}
              icono={<IconoPersonas className="size-5" />}
              detalle="Distintos, según las compras cargadas"
            />
            <Kpi
              etiqueta="Última compra"
              valor={resumen.ultimaFecha ? formatFecha(resumen.ultimaFecha) : '—'}
              icono={<IconoCalendario className="size-5" />}
              detalle={
                resumen.ultima
                  ? `${formatPesos(resumen.ultima.totalCentavos)}${resumen.ultima.proveedor ? ` · ${resumen.ultima.proveedor}` : ''}`
                  : 'Todavía no hay compras vigentes'
              }
            />
          </GrillaKpis>

          {abierto && (
            <PanelFiltros id={idFiltros}>
              <Field
                label="Buscar"
                placeholder="Proveedor o insumo"
                value={filtros.q}
                onChange={(e) => fijar('q', e.target.value)}
              />
              <Field label="Desde" type="date" value={filtros.desde} max={filtros.hasta || undefined} onChange={(e) => fijar('desde', e.target.value)} />
              <Field label="Hasta" type="date" value={filtros.hasta} min={filtros.desde || undefined} onChange={(e) => fijar('hasta', e.target.value)} />
              <div className="space-y-1.5">
                <label htmlFor={`${idFiltros}-estado`} className="block text-sm font-semibold">
                  Estado
                </label>
                <Select
                  id={`${idFiltros}-estado`}
                  value={filtros.estado}
                  onChange={(e) => fijar('estado', e.target.value === 'vigentes' ? '' : e.target.value)}
                >
                  <option value="vigentes">Vigentes</option>
                  <option value="anuladas">Anuladas</option>
                  <option value="todas">Todas</option>
                </Select>
              </div>
            </PanelFiltros>
          )}

          {activos > 0 && lista.length > 0 && (
            <ResumenFiltrado
              mostrando={lista.length}
              total={todas.length}
              unidad={['compra', 'compras']}
              onLimpiar={limpiarFiltros}
            />
          )}

          {lista.length === 0 ? (
            activos > 0 ? (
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
              <EmptyState title="Todavía no hay compras vigentes">
                Las compras anuladas no se muestran: para verlas, abrí Filtros y elegí el estado “Anuladas” o “Todas”.
              </EmptyState>
            )
          ) : (
            <TablaCompras
              lista={lista}
              anulandoId={anular.isPending ? anular.variables : undefined}
              onAnular={handleAnular}
              search={location.search}
            />
          )}
        </>
      )}

      {/* /compras/nueva and /compras/:id/editar render their dialog here, over the list. */}
      <Outlet />
    </>
  )
}

/** Change vs last month, only when last month has spending to compare with. */
function Variacion({ variacion }: { variacion: number | null }) {
  if (variacion == null) return <>Sin gasto el mes anterior para comparar</>
  const Flecha = variacion < 0 ? IconoBaja : IconoSube
  return (
    <span className="inline-flex items-center gap-1">
      {variacion !== 0 && <Flecha className="size-4" />}
      <span className="dinero font-semibold text-ink">{variacion === 0 ? '0 %' : `${porcentaje.format(variacion)} %`}</span>
      vs. mes anterior
    </span>
  )
}

type TablaProps = {
  lista: CompraVista[]
  anulandoId: number | undefined
  onAnular: (vista: CompraVista) => void
  search: string
}

function TablaCompras({ lista, anulandoId, onAnular, search }: TablaProps) {
  const [expandidas, setExpandidas] = useState<Set<number>>(new Set())
  const idBase = useId()

  function alternar(id: number) {
    setExpandidas((actuales) => {
      const siguientes = new Set(actuales)
      if (!siguientes.delete(id)) siguientes.add(id)
      return siguientes
    })
  }

  return (
    <Tabla aria-label="Compras">
      <CabeceraTabla>
        <Fila>
          <Cabecera>N.º</Cabecera>
          <Cabecera>Fecha</Cabecera>
          <Cabecera>Proveedor</Cabecera>
          <Cabecera>Ítems</Cabecera>
          <Cabecera className="text-right">Total</Cabecera>
          <Cabecera>Estado</Cabecera>
          <Cabecera className="text-right">Acciones</Cabecera>
        </Fila>
      </CabeceraTabla>

      {lista.map((vista) => {
        const { compra, numero } = vista
        const abierta = expandidas.has(compra.id)
        const idDetalle = `${idBase}-${compra.id}`

        return (
          <GrupoFilas key={compra.id} className={cn(compra.anulada && 'bg-page text-soft')}>
            <Fila>
              <Celda etiqueta="N.º" className="dinero font-semibold">
                {formatNumero(numero)}
              </Celda>
              <Celda etiqueta="Fecha" className="dinero whitespace-nowrap">
                {formatFecha(compra.fecha)}
              </Celda>
              <Celda etiqueta="Proveedor">{compra.proveedor ?? <span className="text-soft">Sin proveedor</span>}</Celda>
              <Celda etiqueta="Ítems">
                <button
                  type="button"
                  aria-expanded={abierta}
                  aria-controls={idDetalle}
                  onClick={() => alternar(compra.id)}
                  className="-mx-2 inline-flex min-h-10 items-center gap-2 rounded-control px-2 text-left hover:bg-wash max-sm:flex-row-reverse"
                >
                  <span>
                    <span className="font-semibold">
                      {compra.items.length} {compra.items.length === 1 ? 'ítem' : 'ítems'}
                    </span>
                    <span className="block text-xs text-soft">{resumenItems(compra)}</span>
                  </span>
                  <IconoAbajo className={cn('size-4 shrink-0 transition-transform duration-200', abierta && 'rotate-180')} />
                </button>
              </Celda>
              <Celda etiqueta="Total" className="text-right">
                <span className={cn('dinero font-semibold', compra.anulada && 'line-through')}>
                  {formatPesos(compra.totalCentavos)}
                </span>
              </Celda>
              <Celda etiqueta="Estado">
                {compra.anulada ? <Insignia tono="apagada">Anulada</Insignia> : <Insignia tono="ok">Vigente</Insignia>}
              </Celda>
              <Celda className={cn('sm:text-right', compra.anulada && 'max-sm:hidden')}>
                {!compra.anulada && (
                  <div className="flex gap-2 sm:justify-end">
                    <ButtonLink
                      to={{ pathname: `/compras/${compra.id}/editar`, search }}
                      state={estadoModal}
                      variant="secondary"
                      aria-label={`Editar compra N.º ${formatNumero(numero)}`}
                    >
                      <IconoEditar className="size-4" />
                      Editar
                    </ButtonLink>
                    <Button
                      variant="danger"
                      aria-label={`Anular compra N.º ${formatNumero(numero)}`}
                      onClick={() => onAnular(vista)}
                      disabled={anulandoId === compra.id}
                    >
                      <IconoAnular className="size-4" />
                      {anulandoId === compra.id ? 'Anulando…' : 'Anular'}
                    </Button>
                  </div>
                )}
              </Celda>
            </Fila>

            {abierta && (
              <tr role="row" id={idDetalle}>
                <td role="cell" colSpan={7} className="bg-wash px-4 py-3 max-sm:block max-sm:-mx-4 max-sm:mt-2">
                  <DetalleItems compra={compra} />
                </td>
              </tr>
            )}
          </GrupoFilas>
        )
      })}
    </Tabla>
  )
}

function DetalleItems({ compra }: { compra: Compra }) {
  return (
    <div>
      <ul className="divide-y divide-line">
        {compra.items.map((item) => (
          <li key={item.insumoId} className="flex items-baseline justify-between gap-4 py-2">
            <span className="min-w-0">
              <span className="block font-medium text-ink">{item.insumoNombre}</span>
              <span className="dinero block text-xs text-soft">{formatCantidad(item.cantidad, item.unidadBase)}</span>
            </span>
            <span className="dinero shrink-0 font-semibold text-ink">{formatPesos(item.costoCentavos)}</span>
          </li>
        ))}
      </ul>
      <p className="mt-2 text-xs text-soft">
        {compra.origen === 'ASISTENTE' ? 'Cargada por el asistente' : 'Carga manual'}
      </p>
    </div>
  )
}

