import { useId } from 'react'
import { Outlet, useLocation } from 'react-router'
import { cn } from '../../shared/lib/cn'
import { formatPesos } from '../../shared/lib/dinero'
import { mensajeDeError } from '../../shared/lib/errores'
import { estadoModal } from '../../shared/lib/useCerrarModal'
import { useFiltrosUrl } from '../../shared/lib/useFiltrosUrl'
import { AccionFila, AccionFilaLink, AccionesFila } from '../../shared/ui/AccionFila'
import { Alert } from '../../shared/ui/Alert'
import { AccionPrincipal, BarraHerramientas, Segmentado } from '../../shared/ui/BarraHerramientas'
import { ButtonLink } from '../../shared/ui/Button'
import { EmptyState } from '../../shared/ui/EmptyState'
import { ErrorState } from '../../shared/ui/ErrorState'
import { ItemMovil, ListaMovil } from '../../shared/ui/ListaMovil'
import { PageHeader } from '../../shared/ui/PageHeader'
import { Cargando, Esqueleto } from '../../shared/ui/Skeleton'
import { Cabecera, CabeceraTabla, Celda, Fila, GrupoFilas, Tabla } from '../../shared/ui/Tabla'
import { IconoAnular, IconoEditar, IconoMas, IconoMoneda, IconoReactivar } from '../../shared/ui/icons'
import type { ComboVista, MargenCombo } from './catalogoApi'
import { Inactiva, RangoCombo } from './CeldasCatalogo'
import { diasBreves } from './diasCombo'
import { PestaniasCatalogo } from './PestaniasCatalogo'
import { useCombos, useDesactivarCombo, useMargenes, useReactivarCombo } from './queries'

const OPCIONES_ESTADO = [
  { valor: '', etiqueta: 'Activos' },
  { valor: 'todos', etiqueta: 'Todos' },
] as const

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
  const idEstado = useId()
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
      />
      <PestaniasCatalogo />
      {error && <Alert className="mb-4">{mensajeDeError(error)}</Alert>}
      {margenes.isError && <Alert className="mb-4">No se pudieron calcular los márgenes: {mensajeDeError(margenes.error)}</Alert>}

      <BarraHerramientas>
        <Segmentado
          leyenda="Estado"
          nombre={`${idEstado}-estado`}
          opciones={OPCIONES_ESTADO}
          valor={todos ? 'todos' : ''}
          onCambiar={(valor) => fijar('estado', valor, [])}
        />
        <AccionPrincipal>{nuevo}</AccionPrincipal>
      </BarraHerramientas>

      {combos.isPending ? (
        <Cargando etiqueta="Cargando combos…">
          <Esqueleto className="h-40 w-full" />
        </Cargando>
      ) : combos.isError ? (
        <ErrorState error={combos.error} title="No se pudieron cargar los combos" onRetry={() => void combos.refetch()} />
      ) : combos.data.length === 0 ? (
        <EmptyState title="Todavía no hay combos" icon={<IconoMoneda className="size-5" />} action={nuevo}>
          Sin combos, todo se cobra por unidad.
        </EmptyState>
      ) : lista.length === 0 ? (
        <EmptyState title="No hay combos activos" icon={<IconoMoneda className="size-5" />} action={nuevo}>
          Los desactivados están en “Todos”.
        </EmptyState>
      ) : (
        <>
          <TablaCombos lista={lista} acciones={acciones} />
          <ListaCombosMovil lista={lista} acciones={acciones} />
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
    <AccionesFila>
      <AccionFilaLink
        to={{ pathname: `/catalogo/combos/${combo.id}/editar`, search: acciones.search }}
        state={estadoModal}
        pista="Editar"
        nombre={`Editar ${combo.nombre}`}
        icono={<IconoEditar className="size-4.5" />}
      />
      {combo.activo ? (
        <AccionFila
          peligro
          pista={ocupado ? 'Desactivando…' : 'Desactivar'}
          nombre={ocupado ? `Desactivando ${combo.nombre}` : `Desactivar ${combo.nombre}`}
          icono={<IconoAnular className="size-4.5" />}
          disabled={ocupado}
          onClick={() => acciones.onActivo(combo, false)}
        />
      ) : (
        <AccionFila
          pista={ocupado ? 'Reactivando…' : 'Reactivar'}
          nombre={ocupado ? `Reactivando ${combo.nombre}` : `Reactivar ${combo.nombre}`}
          icono={<IconoReactivar className="size-4.5" />}
          disabled={ocupado}
          onClick={() => acciones.onActivo(combo, true)}
        />
      )}
    </AccionesFila>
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
          <Cabecera>Días</Cabecera>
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
            <Celda etiqueta="Días" className="whitespace-nowrap">
              {diasBreves(combo.dias)}
            </Celda>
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
            <span className="dinero">{combo.cantidad}</span> empanadas · {tarifasDe(combo)} · {diasBreves(combo.dias)}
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
