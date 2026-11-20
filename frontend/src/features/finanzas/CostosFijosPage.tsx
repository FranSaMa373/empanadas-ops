import { Outlet, useLocation } from 'react-router'
import { cn } from '../../shared/lib/cn'
import { formatPesos } from '../../shared/lib/dinero'
import { mensajeDeError } from '../../shared/lib/errores'
import { formatFecha } from '../../shared/lib/fechas'
import { estadoModal } from '../../shared/lib/useCerrarModal'
import { useFiltrosUrl } from '../../shared/lib/useFiltrosUrl'
import { Alert } from '../../shared/ui/Alert'
import { Button, ButtonLink } from '../../shared/ui/Button'
import { EmptyState } from '../../shared/ui/EmptyState'
import { ErrorState } from '../../shared/ui/ErrorState'
import { ItemMovil, ListaMovil } from '../../shared/ui/ListaMovil'
import { PageHeader } from '../../shared/ui/PageHeader'
import { Cargando, Esqueleto } from '../../shared/ui/Skeleton'
import { Cabecera, CabeceraTabla, Celda, Fila, GrupoFilas, Tabla } from '../../shared/ui/Tabla'
import { IconoCalendario, IconoMas } from '../../shared/ui/icons'
import { AccionesCosto, ConceptoCosto, type Acciones } from './AccionesCosto'
import { etiquetaCategoria, etiquetaFrecuencia, type CostoFijoFila } from './finanzasApi'
import { PestaniasCostosFijos } from './PestaniasCostosFijos'
import { useCostosFijos, useDesactivarCostoFijo, useReactivarCostoFijo, useResumen } from './queries'
import { ResumenCostos } from './ResumenCostos'

/** Route /costos-fijos: what the shop pays whether it sells or not. Inactive ones are hidden until asked for (?estado=todos). */
export function CostosFijosPage() {
  const costos = useCostosFijos()
  const resumen = useResumen()
  const { search } = useLocation()
  const { leer, fijar } = useFiltrosUrl()
  const desactivar = useDesactivarCostoFijo()
  const reactivar = useReactivarCostoFijo()
  const todos = leer('estado') === 'todos'
  const inactivos = costos.data?.filter((c) => !c.activo).length ?? 0
  const activos = (costos.data?.length ?? 0) - inactivos
  const lista = costos.data?.filter((c) => todos || c.activo) ?? []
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
    <ButtonLink to={{ pathname: '/costos-fijos/nuevo', search }} state={estadoModal}>
      <IconoMas className="size-4.5" />
      Nuevo costo fijo
    </ButtonLink>
  )

  return (
    <>
      <PageHeader
        title="Costos fijos"
        description="Lo que pagás vendas o no, cada uno con su frecuencia. El sistema lo pasa a semana y a mes."
        actions={nuevo}
      />
      <PestaniasCostosFijos />
      {error && <Alert className="mb-4">{mensajeDeError(error)}</Alert>}

      {costos.isPending ? (
        <Cargando etiqueta="Cargando costos fijos…">
          <Esqueleto className="mb-4 h-24 w-full" />
          <Esqueleto className="h-40 w-full" />
        </Cargando>
      ) : costos.isError ? (
        <ErrorState error={costos.error} title="No se pudieron cargar los costos fijos" onRetry={() => void costos.refetch()} />
      ) : costos.data.length === 0 ? (
        <EmptyState
          title="Todavía no cargaste costos fijos"
          icon={<IconoCalendario className="size-7" />}
          action={
            <ButtonLink to="/costos-fijos/nuevo" state={estadoModal}>
              Cargar el primero
            </ButtonLink>
          }
        >
          Son los gastos que pagás aunque no vendas una empanada: el alquiler, la luz, el gas, los sueldos (una línea por
          persona, en Sueldos). Cargá cada uno con el monto como te llega y cada cuánto lo pagás.
        </EmptyState>
      ) : (
        <>
          {activos > 0 &&
            (resumen.isError ? (
              <Alert className="mb-4">{mensajeDeError(resumen.error, 'No se pudieron calcular los totales.')}</Alert>
            ) : resumen.data ? (
              <ResumenCostos resumen={resumen.data} />
            ) : (
              <Esqueleto className="mb-4 h-24 w-full" />
            ))}
          {lista.length === 0 ? (
            <p className="rounded-panel border border-dashed border-line-strong bg-panel p-4 text-base text-soft">
              No hay costos fijos activos. Los desactivados no cuentan en los totales ni en el equilibrio.
            </p>
          ) : (
            <>
              <TablaCostos lista={lista} acciones={acciones} />
              <ListaCostosMovil lista={lista} acciones={acciones} />
            </>
          )}
          {(inactivos > 0 || todos) && (
            <Button variant="ghost" className="mt-3" onClick={() => fijar('estado', todos ? '' : 'todos', [])}>
              {todos ? 'Ocultar inactivos' : `Ver inactivos (${inactivos})`}
            </Button>
          )}
        </>
      )}

      {/* /costos-fijos/nuevo, /:id, /:id/editar and /:id/monto render their dialog here. */}
      <Outlet />
    </>
  )
}

type ListaProps = { lista: CostoFijoFila[]; acciones: Acciones }

function Pesos({ centavos, className }: { centavos: number; className?: string }) {
  return <span className={cn('dinero whitespace-nowrap', className)}>{formatPesos(centavos)}</span>
}

function TablaCostos({ lista, acciones }: ListaProps) {
  return (
    <Tabla aria-label="Costos fijos" soloEscritorio>
      <CabeceraTabla>
        <Fila>
          <Cabecera lado="principal">Concepto</Cabecera>
          <Cabecera>Categoría</Cabecera>
          <Cabecera>Frecuencia</Cabecera>
          <Cabecera>Monto</Cabecera>
          <Cabecera>Por semana</Cabecera>
          <Cabecera>Por mes</Cabecera>
          <Cabecera>Acciones</Cabecera>
        </Fila>
      </CabeceraTabla>
      {lista.map((costo) => (
        <GrupoFilas key={costo.id} className={cn(!costo.activo && 'bg-page text-soft')}>
          <Fila>
            <Celda etiqueta="Concepto" lado="principal" className="font-semibold">
              <ConceptoCosto costo={costo} />
            </Celda>
            <Celda etiqueta="Categoría">
              {etiquetaCategoria[costo.categoria]}
            </Celda>
            <Celda etiqueta="Frecuencia">
              {etiquetaFrecuencia[costo.frecuencia]}
            </Celda>
            <Celda etiqueta="Monto">
              <Pesos centavos={costo.montoActual} />
              <span className="dinero block text-xs text-soft">desde {formatFecha(costo.vigenteDesde)}</span>
            </Celda>
            <Celda etiqueta="Por semana">
              <Pesos centavos={costo.semanal} />
            </Celda>
            <Celda etiqueta="Por mes">
              <Pesos centavos={costo.mensual} className="font-semibold" />
            </Celda>
            <Celda className="py-1">
              <AccionesCosto costo={costo} acciones={acciones} />
            </Celda>
          </Fila>
        </GrupoFilas>
      ))}
    </Tabla>
  )
}

/** Below 640px: concept and amount per month on one line, category, frequency and the amount as paid on the next. */
function ListaCostosMovil({ lista, acciones }: ListaProps) {
  return (
    <ListaMovil aria-label="Costos fijos">
      {lista.map((costo) => (
        <ItemMovil key={costo.id} className={cn(!costo.activo && 'bg-page text-soft')}>
          <div className="flex items-start justify-between gap-3">
            <p className="min-w-0 font-semibold break-words">
              <ConceptoCosto costo={costo} />
            </p>
            <p className="shrink-0 text-right">
              <Pesos centavos={costo.mensual} className="text-lg font-semibold" />
              <span className="text-sm text-soft"> /mes</span>
            </p>
          </div>
          <p className="mt-0.5 text-sm text-soft">
            {etiquetaCategoria[costo.categoria]} · {etiquetaFrecuencia[costo.frecuencia]}{' '}
            <Pesos centavos={costo.montoActual} /> · <Pesos centavos={costo.semanal} /> /sem
          </p>
          <div className="mt-2">
            <AccionesCosto costo={costo} acciones={acciones} />
          </div>
        </ItemMovil>
      ))}
    </ListaMovil>
  )
}
