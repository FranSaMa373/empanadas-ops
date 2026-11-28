import { useEffect, useId, useState } from 'react'
import { Outlet, useLocation } from 'react-router'
import { formatPesos } from '../../shared/lib/dinero'
import { mensajeDeError } from '../../shared/lib/errores'
import { estadoModal } from '../../shared/lib/useCerrarModal'
import { useFiltrosUrl } from '../../shared/lib/useFiltrosUrl'
import { useOrdenUrl } from '../../shared/lib/useOrdenUrl'
import { Alert } from '../../shared/ui/Alert'
import { Button, ButtonLink } from '../../shared/ui/Button'
import { EmptyState } from '../../shared/ui/EmptyState'
import { ErrorState } from '../../shared/ui/ErrorState'
import { BotonFiltros, ResumenFiltrado } from '../../shared/ui/Filtros'
import { AccionPrincipal, BarraHerramientas, CampoBuscar, Segmentado } from '../../shared/ui/BarraHerramientas'
import { PageHeader } from '../../shared/ui/PageHeader'
import { Cargando, Esqueleto } from '../../shared/ui/Skeleton'
import { IconoCalendario, IconoMas } from '../../shared/ui/icons'
import { PestaniasConfiguracion } from '../configuracion/PestaniasConfiguracion'
import type { Acciones } from './AccionesCosto'
import {
  CLAVES_FILTRO_COSTOS,
  COLUMNAS_ORDEN_COSTOS,
  esCategoria,
  esEstadoCostos,
  esFrecuencia,
  filtrarCostos,
  filtrosActivos,
  ordenarCostos,
  ORDEN_COSTOS_POR_DEFECTO,
  sumaFiltrada,
  type FiltrosCostos,
} from './costosVista'
import { FiltrosCostosPanel } from './FiltrosCostosPanel'
import { useCostosFijos, useDesactivarCostoFijo, useReactivarCostoFijo, useResumen } from './queries'
import { ResumenCostos } from './ResumenCostos'
import { ListaCostosMovil, TablaCostos } from './TablaCostos'

const ESPERA_BUSQUEDA_MS = 300

const OPCIONES_ESTADO = [
  { valor: '', etiqueta: 'Activos' },
  { valor: 'inactivos', etiqueta: 'Inactivos' },
  { valor: 'todos', etiqueta: 'Todos' },
] as const satisfies readonly { valor: FiltrosCostos['estado']; etiqueta: string }[]
const CAMPOS_ORDEN = COLUMNAS_ORDEN_COSTOS.map((c) => c.campo)

/**
 * Route /configuracion/costos-fijos (Configuración > Costos fijos, S9): what the shop pays whether it sells or not. One shop has a handful of
 * fixed costs, so every one (active or not) is fetched once and filtered and sorted here;
 * filters and order live in the URL (?q=&categoria=&frecuencia=&estado=&orden=).
 */
export function CostosFijosPage() {
  const costos = useCostosFijos()
  const resumen = useResumen()
  const { search } = useLocation()
  const { leer, fijar, limpiar } = useFiltrosUrl()
  const idFiltros = useId()
  const desactivar = useDesactivarCostoFijo()
  const reactivar = useReactivarCostoFijo()
  const { orden, fijarOrden, ordenarPor } = useOrdenUrl(CAMPOS_ORDEN, ORDEN_COSTOS_POR_DEFECTO)

  const q = leer('q')
  const categoriaUrl = leer('categoria')
  const frecuenciaUrl = leer('frecuencia')
  const estadoUrl = leer('estado')
  const filtros: FiltrosCostos = {
    q,
    categoria: esCategoria(categoriaUrl) ? categoriaUrl : '',
    frecuencia: esFrecuencia(frecuenciaUrl) ? frecuenciaUrl : '',
    estado: esEstadoCostos(estadoUrl) ? estadoUrl : '',
  }
  const activos = filtrosActivos(filtros)
  // Search and status sit in the toolbar; the "Filtros" button counts only what its panel holds.
  const activosPanel = (filtros.categoria ? 1 : 0) + (filtros.frecuencia ? 1 : 0)
  const [abierto, setAbierto] = useState(activosPanel > 0)

  // What the person types; it reaches the URL only after a short pause.
  const [texto, setTexto] = useState(q)
  const [qVisto, setQVisto] = useState(q)
  if (q !== qVisto) {
    setQVisto(q)
    if (q !== texto.trim()) setTexto(q)
  }
  useEffect(() => {
    const buscado = texto.trim()
    if (buscado === q) return
    const espera = window.setTimeout(() => fijar('q', buscado), ESPERA_BUSQUEDA_MS)
    return () => window.clearTimeout(espera)
  }, [texto, q, fijar])

  const limpiarFiltros = () => {
    setTexto('')
    limpiar(CLAVES_FILTRO_COSTOS)
  }

  const todos = costos.data ?? []
  const cantidadActivos = todos.filter((c) => c.activo).length
  const lista = ordenarCostos(filtrarCostos(todos, filtros), orden)
  const deEseEstado = filtrarCostos(todos, { q: '', categoria: '', frecuencia: '', estado: filtros.estado })
  const filtrado = sumaFiltrada(lista)

  const error = desactivar.error ?? reactivar.error
  const acciones: Acciones = {
    search,
    ocupado: desactivar.isPending ? desactivar.variables : reactivar.isPending ? reactivar.variables : undefined,
    onActivo: (c, activar) => {
      desactivar.reset()
      reactivar.reset()
      void (activar ? reactivar : desactivar).mutateAsync(c.id).catch(() => undefined)
    },
  }
  const nuevo = (
    <ButtonLink to={{ pathname: '/configuracion/costos-fijos/nuevo', search }} state={estadoModal}>
      <IconoMas className="size-4.5" />
      Nuevo costo fijo
    </ButtonLink>
  )

  return (
    <>
      <PageHeader title="Configuración" />
      <PestaniasConfiguracion />
      {error && <Alert className="mb-4">{mensajeDeError(error)}</Alert>}

      {/* The cards are always the totals of every active cost, whatever the filters show; only with data. */}
      {costos.isSuccess &&
        cantidadActivos > 0 &&
        (resumen.isError ? (
          <Alert className="mb-4">{mensajeDeError(resumen.error, 'No se pudieron calcular los totales.')}</Alert>
        ) : resumen.data ? (
          <ResumenCostos resumen={resumen.data} />
        ) : (
          <Esqueleto className="mb-4 h-24 w-full" />
        ))}

      {/* Same toolbar as Insumos, always mounted: visible while loading, on error and with no costs,
          and it keeps focus across filter changes. Category, frequency and order live in "Filtros". */}
      <BarraHerramientas>
        <CampoBuscar
          etiqueta="Buscar costo fijo"
          placeholder="Buscar concepto"
          value={texto}
          onChange={(e) => setTexto(e.target.value)}
        />
        <Segmentado
          leyenda="Estado"
          nombre={`${idFiltros}-estado`}
          opciones={OPCIONES_ESTADO}
          valor={filtros.estado}
          onCambiar={(valor) => fijar('estado', valor)}
        />
        <BotonFiltros abierto={abierto} activos={activosPanel} controla={idFiltros} onClick={() => setAbierto((v) => !v)} />
        <AccionPrincipal>{nuevo}</AccionPrincipal>
      </BarraHerramientas>

      {abierto && (
        <FiltrosCostosPanel id={idFiltros} filtros={filtros} fijar={fijar} orden={orden} onCambiarOrden={fijarOrden} />
      )}

      {/* Only the list area changes with the query's state. */}
      {costos.isPending ? (
        <Cargando etiqueta="Cargando costos fijos…">
          <Esqueleto className="h-40 w-full" />
        </Cargando>
      ) : costos.isError ? (
        <ErrorState error={costos.error} title="No se pudieron cargar los costos fijos" onRetry={() => void costos.refetch()} />
      ) : todos.length === 0 ? (
        <EmptyState
          title="Todavía no cargaste costos fijos"
          icon={<IconoCalendario className="size-5" />}
          action={
            <ButtonLink to="/configuracion/costos-fijos/nuevo" state={estadoModal}>
              Cargar el primero
            </ButtonLink>
          }
        >
          Alquiler, luz, gas, sueldos: lo que pagás vendas o no.
        </EmptyState>
      ) : (
        <>
          {activos > 0 && lista.length > 0 && (
            <>
              <ResumenFiltrado
                mostrando={lista.length}
                total={deEseEstado.length}
                unidad={['costo fijo', 'costos fijos']}
                onLimpiar={limpiarFiltros}
              />
              {filtrado.cantidad > 0 && (
                <p className="-mt-1 mb-3 text-sm text-soft">
                  Filtrado: <span className="dinero font-semibold text-ink">{formatPesos(filtrado.semanal)}</span> por
                  semana · <span className="dinero font-semibold text-ink">{formatPesos(filtrado.mensual)}</span> por mes
                  {filtrado.cantidad < lista.length && ' (solo los activos)'}
                </p>
              )}
            </>
          )}

          {lista.length === 0 && activos === 0 ? (
            // Only inactive costs exist: the default view (active ones) is empty.
            <EmptyState title="No hay costos fijos activos" icon={<IconoCalendario className="size-5" />} action={nuevo}>
              Los desactivados no cuentan en los totales; están en “Inactivos”.
            </EmptyState>
          ) : lista.length === 0 ? (
            <EmptyState
              title="Ningún costo fijo coincide con los filtros"
              action={
                <Button variant="secondary" onClick={limpiarFiltros}>
                  Limpiar filtros
                </Button>
              }
            />
          ) : (
            <>
              <TablaCostos lista={lista} acciones={acciones} orden={orden} onOrdenar={ordenarPor} />
              <ListaCostosMovil lista={lista} acciones={acciones} />
            </>
          )}
        </>
      )}

      {/* /configuracion/costos-fijos/nuevo, /:id, /:id/editar and /:id/monto render their dialog here. */}
      <Outlet />
    </>
  )
}
