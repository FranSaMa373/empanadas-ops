import { Outlet, useLocation } from 'react-router'
import { cn } from '../../shared/lib/cn'
import { formatPesos } from '../../shared/lib/dinero'
import { mensajeDeError } from '../../shared/lib/errores'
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
import { Tooltip } from '../../shared/ui/Tooltip'
import { IconoAnular, IconoEditar, IconoMas, IconoMoneda, IconoOjo, IconoReactivar } from '../../shared/ui/icons'
import type { ComboVista, MargenCombo } from './catalogoApi'
import { Inactiva, RangoCombo } from './CeldasCatalogo'
import { PestaniasCatalogo } from './PestaniasCatalogo'
import { useCombos, useDesactivarCombo, useMargenes, useReactivarCombo } from './queries'

type Acciones = {
  search: string
  ocupado: number | undefined
  margenDe: (combo: ComboVista) => MargenCombo | undefined
  onActivo: (c: ComboVista, activar: boolean) => void
}

/** Route /catalogo/combos: fixed quantity at a fixed price ("2,5 docenas con lomo"). */
export function CombosPage() {
  const combos = useCombos()
  const margenes = useMargenes()
  const { search } = useLocation()
  const { leer, fijar } = useFiltrosUrl()
  const desactivar = useDesactivarCombo()
  const reactivar = useReactivarCombo()
  const todos = leer('estado') === 'todos'
  const inactivos = combos.data?.filter((c) => !c.activo).length ?? 0
  const lista = combos.data?.filter((c) => todos || c.activo) ?? []
  const error = desactivar.error ?? reactivar.error
  const acciones: Acciones = {
    search,
    ocupado: desactivar.isPending ? desactivar.variables : reactivar.isPending ? reactivar.variables : undefined,
    margenDe: (combo) => margenes.data?.combos.find((m) => m.comboId === combo.id),
    onActivo: (c, activar) => {
      desactivar.reset()
      reactivar.reset()
      void (activar ? reactivar : desactivar).mutateAsync(c.id).catch(() => undefined)
    },
  }
  const nuevo = (
    <ButtonLink to={{ pathname: '/catalogo/combos/nuevo', search }} state={estadoModal}>
      <IconoMas className="size-4.5" />
      Nuevo combo
    </ButtonLink>
  )

  return (
    <>
      <PageHeader
        title="Catálogo"
        description="Una cantidad fija de empanadas a un precio fijo. El margen va del gusto más caro de hacer al más barato."
        actions={nuevo}
      />
      <PestaniasCatalogo />
      {error && <Alert className="mb-4">{mensajeDeError(error)}</Alert>}
      {margenes.isError && <Alert className="mb-4">No se pudieron calcular los márgenes: {mensajeDeError(margenes.error)}</Alert>}

      {combos.isPending ? (
        <Cargando etiqueta="Cargando combos…">
          <Esqueleto className="h-40 w-full" />
        </Cargando>
      ) : combos.isError ? (
        <ErrorState error={combos.error} title="No se pudieron cargar los combos" onRetry={() => void combos.refetch()} />
      ) : combos.data.length === 0 ? (
        <EmptyState title="Todavía no hay combos" icon={<IconoMoneda className="size-5" />} action={nuevo}>
          Fuera de los combos todo se cobra por unidad. Armá uno para cada oferta: por ejemplo, 2 docenas y media con
          lomo a un precio y otro sin lomo más barato.
        </EmptyState>
      ) : (
        <>
          <div className="mb-3 flex min-h-11 flex-wrap items-center justify-between gap-x-3 gap-y-2">
            <p className="text-sm text-soft">
              <span className="dinero font-semibold text-ink">{lista.length}</span>{' '}
              {lista.length === 1 ? 'combo' : 'combos'}
              {todos ? '' : lista.length === 1 ? ' activo' : ' activos'}
            </p>
            {(inactivos > 0 || todos) && (
              <Button variant="ghost" onClick={() => fijar('estado', todos ? '' : 'todos', [])}>
                <IconoOjo className="size-4.5" />
                {todos ? 'Ocultar inactivos' : `Ver inactivos (${inactivos})`}
              </Button>
            )}
          </div>
          {lista.length > 0 && (
            <>
              <TablaCombos lista={lista} acciones={acciones} />
              <ListaCombosMovil lista={lista} acciones={acciones} />
            </>
          )}
        </>
      )}

      {/* /catalogo/combos/nuevo and /:id/editar render their dialog here. */}
      <Outlet />
    </>
  )
}

function AccionesCombo({ combo, acciones }: { combo: ComboVista; acciones: Acciones }) {
  const ocupado = acciones.ocupado === combo.id
  return (
    <div className="flex gap-2 sm:justify-end sm:gap-1.5">
      <Tooltip texto="Editar">
        <ButtonLink
          to={{ pathname: `/catalogo/combos/${combo.id}/editar`, search: acciones.search }}
          state={estadoModal}
          variant="secondary"
          icono
          aria-label={`Editar ${combo.nombre}`}
        >
          <IconoEditar className="size-4.5" />
        </ButtonLink>
      </Tooltip>
      <Tooltip texto={combo.activo ? 'Desactivar' : 'Reactivar'}>
        <Button
          variant={combo.activo ? 'danger-quiet' : 'secondary'}
          icono
          disabled={ocupado}
          aria-label={`${combo.activo ? 'Desactivar' : 'Reactivar'} ${combo.nombre}`}
          onClick={() => acciones.onActivo(combo, !combo.activo)}
        >
          {combo.activo ? <IconoAnular className="size-4.5" /> : <IconoReactivar className="size-4.5" />}
        </Button>
      </Tooltip>
    </div>
  )
}

type ListaProps = { lista: ComboVista[]; acciones: Acciones }

function Nombre({ combo }: { combo: ComboVista }) {
  return (
    <span className="inline-flex flex-wrap items-center gap-x-2 gap-y-1">
      {combo.nombre}
      {!combo.activo && <Inactiva>Inactivo</Inactiva>}
    </span>
  )
}

const tarifasDe = (combo: ComboVista) => combo.tarifas.map((t) => t.nombre).join(', ')

function TablaCombos({ lista, acciones }: ListaProps) {
  return (
    <Tabla aria-label="Combos" soloEscritorio>
      <CabeceraTabla>
        <Fila>
          <Cabecera lado="principal">Combo</Cabecera>
          <Cabecera>Empanadas</Cabecera>
          <Cabecera>Tarifas</Cabecera>
          <Cabecera>Precio</Cabecera>
          <Cabecera>Margen</Cabecera>
          <Cabecera>Acciones</Cabecera>
        </Fila>
      </CabeceraTabla>
      {lista.map((combo) => (
        <GrupoFilas key={combo.id} className={cn(!combo.activo && 'text-soft')}>
          <Fila>
            <Celda etiqueta="Combo" lado="principal" className="font-semibold">
              <Nombre combo={combo} />
            </Celda>
            <Celda etiqueta="Empanadas" className="dinero">
              {combo.cantidad}
            </Celda>
            <Celda etiqueta="Tarifas">{tarifasDe(combo)}</Celda>
            <Celda etiqueta="Precio" className="dinero whitespace-nowrap">
              {formatPesos(combo.precio)}
            </Celda>
            <Celda etiqueta="Margen">{combo.activo ? <RangoCombo margen={acciones.margenDe(combo)} /> : '—'}</Celda>
            <Celda className="py-1">
              <AccionesCombo combo={combo} acciones={acciones} />
            </Celda>
          </Fila>
        </GrupoFilas>
      ))}
    </Tabla>
  )
}

function ListaCombosMovil({ lista, acciones }: ListaProps) {
  return (
    <ListaMovil aria-label="Combos">
      {lista.map((combo) => (
        <ItemMovil key={combo.id} className={cn(!combo.activo && 'text-soft')}>
          <div className="flex items-start justify-between gap-3">
            <p className="min-w-0 font-semibold break-words">
              <Nombre combo={combo} />
            </p>
            <span className="dinero shrink-0 font-semibold">{formatPesos(combo.precio)}</span>
          </div>
          <p className="mt-0.5 text-sm text-soft">
            <span className="dinero">{combo.cantidad}</span> empanadas · {tarifasDe(combo)}
          </p>
          {combo.activo && (
            <p className="mt-0.5 text-sm text-soft">
              Margen <RangoCombo margen={acciones.margenDe(combo)} />
            </p>
          )}
          <div className="mt-2">
            <AccionesCombo combo={combo} acciones={acciones} />
          </div>
        </ItemMovil>
      ))}
    </ListaMovil>
  )
}
