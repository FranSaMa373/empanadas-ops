import { useId } from 'react'
import { Outlet, useLocation } from 'react-router'
import { cn } from '../../shared/lib/cn'
import { mensajeDeError } from '../../shared/lib/errores'
import { estadoModal } from '../../shared/lib/useCerrarModal'
import { useFiltrosUrl } from '../../shared/lib/useFiltrosUrl'
import { AccionFila, AccionFilaLink, AccionesFila } from '../../shared/ui/AccionFila'
import { Alert } from '../../shared/ui/Alert'
import { AccionPrincipal, BarraHerramientas, Segmentado } from '../../shared/ui/BarraHerramientas'
import { ButtonLink } from '../../shared/ui/Button'
import { ErrorState } from '../../shared/ui/ErrorState'
import { ItemMovil, ListaMovil } from '../../shared/ui/ListaMovil'
import { PageHeader } from '../../shared/ui/PageHeader'
import { Cargando, Esqueleto } from '../../shared/ui/Skeleton'
import { Cabecera, CabeceraTabla, Celda, Fila, GrupoFilas, Tabla } from '../../shared/ui/Tabla'
import { IconoAnular, IconoEditar, IconoMas, IconoReactivar } from '../../shared/ui/icons'
import type { TarifaVista } from './catalogoApi'
import { Inactiva, Precio } from './CeldasCatalogo'
import { PestaniasCatalogo } from './PestaniasCatalogo'
import { useDesactivarTarifa, useReactivarTarifa, useTarifas } from './queries'

const OPCIONES_ESTADO = [
  { valor: '', etiqueta: 'Activas' },
  { valor: 'todas', etiqueta: 'Todas' },
] as const

type Acciones = { search: string; ocupado: number | undefined; onActivo: (t: TarifaVista, activar: boolean) => void }

/** Route /catalogo/tarifas: the price lists. Inactive ones are hidden until asked for (?estado=todas). */
export function TarifasPage() {
  const tarifas = useTarifas()
  const { search } = useLocation()
  const { leer, fijar } = useFiltrosUrl()
  const desactivar = useDesactivarTarifa()
  const reactivar = useReactivarTarifa()
  const todas = leer('estado') === 'todas'
  const idEstado = useId()
  const lista = tarifas.data?.filter((t) => todas || t.activo) ?? []
  const error = desactivar.error ?? reactivar.error
  const acciones: Acciones = {
    search,
    ocupado: desactivar.isPending ? desactivar.variables : reactivar.isPending ? reactivar.variables : undefined,
    onActivo: (t, activar) => {
      desactivar.reset()
      reactivar.reset()
      void (activar ? reactivar : desactivar).mutateAsync(t.id).catch(() => undefined)
    },
  }
  const nueva = (
    <ButtonLink to={{ pathname: '/catalogo/tarifas/nueva', search }} state={estadoModal}>
      <IconoMas className="size-4.5" />
      Nueva tarifa
    </ButtonLink>
  )

  return (
    <>
      <PageHeader
        title="Catálogo"
        description="Precio por unidad; la docena es ×12 y la media ×6."
      />
      <PestaniasCatalogo />
      {error && <Alert className="mb-4">{mensajeDeError(error)}</Alert>}

      <BarraHerramientas>
        <Segmentado
          leyenda="Estado"
          nombre={`${idEstado}-estado`}
          opciones={OPCIONES_ESTADO}
          valor={todas ? 'todas' : ''}
          onCambiar={(valor) => fijar('estado', valor, [])}
        />
        <AccionPrincipal>{nueva}</AccionPrincipal>
      </BarraHerramientas>

      {tarifas.isPending ? (
        <Cargando etiqueta="Cargando tarifas…">
          <Esqueleto className="h-40 w-full" />
        </Cargando>
      ) : tarifas.isError ? (
        <ErrorState error={tarifas.error} title="No se pudieron cargar las tarifas" onRetry={() => void tarifas.refetch()} />
      ) : (
        <>
          <TablaTarifas lista={lista} acciones={acciones} />
          <ListaTarifasMovil lista={lista} acciones={acciones} />
        </>
      )}

      {/* /catalogo/tarifas/nueva and /:id/editar render their dialog here. */}
      <Outlet />
    </>
  )
}

function AccionesTarifa({ tarifa, acciones }: { tarifa: TarifaVista; acciones: Acciones }) {
  const ocupado = acciones.ocupado === tarifa.id
  return (
    <AccionesFila>
      <AccionFilaLink
        to={{ pathname: `/catalogo/tarifas/${tarifa.id}/editar`, search: acciones.search }}
        state={estadoModal}
        pista="Editar"
        nombre={`Editar ${tarifa.nombre}`}
        icono={<IconoEditar className="size-4.5" />}
      />
      {tarifa.comun ? null : tarifa.activo ? (
        <AccionFila
          peligro
          pista={ocupado ? 'Desactivando…' : 'Desactivar'}
          nombre={ocupado ? `Desactivando ${tarifa.nombre}` : `Desactivar ${tarifa.nombre}`}
          icono={<IconoAnular className="size-4.5" />}
          disabled={ocupado}
          onClick={() => acciones.onActivo(tarifa, false)}
        />
      ) : (
        <AccionFila
          pista={ocupado ? 'Reactivando…' : 'Reactivar'}
          nombre={ocupado ? `Reactivando ${tarifa.nombre}` : `Reactivar ${tarifa.nombre}`}
          icono={<IconoReactivar className="size-4.5" />}
          disabled={ocupado}
          onClick={() => acciones.onActivo(tarifa, true)}
        />
      )}
    </AccionesFila>
  )
}

type ListaProps = { lista: TarifaVista[]; acciones: Acciones }

function Nombre({ tarifa }: { tarifa: TarifaVista }) {
  return (
    <span className="inline-flex flex-wrap items-center gap-x-2 gap-y-1">
      {tarifa.nombre}
      {tarifa.comun && <span className="text-sm font-normal text-soft">(por defecto)</span>}
      {!tarifa.activo && <Inactiva />}
    </span>
  )
}

function TablaTarifas({ lista, acciones }: ListaProps) {
  return (
    <Tabla aria-label="Tarifas" soloEscritorio>
      <CabeceraTabla>
        <Fila>
          <Cabecera lado="principal">Tarifa</Cabecera>
          <Cabecera>Unidad</Cabecera>
          <Cabecera>Media docena</Cabecera>
          <Cabecera>Docena</Cabecera>
          <Cabecera>Acciones</Cabecera>
        </Fila>
      </CabeceraTabla>
      {lista.map((tarifa) => (
        <GrupoFilas key={tarifa.id} className={cn(!tarifa.activo && 'text-soft')}>
          <Fila>
            <Celda etiqueta="Tarifa" lado="principal" className="font-semibold">
              <Nombre tarifa={tarifa} />
            </Celda>
            <Celda etiqueta="Unidad">
              <Precio centavos={tarifa.precioUnidad} />
            </Celda>
            <Celda etiqueta="Media docena">
              <Precio centavos={tarifa.precioMediaDocena} />
            </Celda>
            <Celda etiqueta="Docena">
              <Precio centavos={tarifa.precioDocena} />
            </Celda>
            <Celda className="py-1">
              <AccionesTarifa tarifa={tarifa} acciones={acciones} />
            </Celda>
          </Fila>
        </GrupoFilas>
      ))}
    </Tabla>
  )
}

function ListaTarifasMovil({ lista, acciones }: ListaProps) {
  return (
    <ListaMovil aria-label="Tarifas">
      {lista.map((tarifa) => (
        <ItemMovil key={tarifa.id} className={cn(!tarifa.activo && 'text-soft')}>
          <div className="flex items-start justify-between gap-3">
            <p className="min-w-0 font-semibold break-words">
              <Nombre tarifa={tarifa} />
            </p>
            <div className="shrink-0 text-right">
              <Precio centavos={tarifa.precioUnidad} />
            </div>
          </div>
          <p className="mt-0.5 text-sm text-soft">
            Docena <Precio centavos={tarifa.precioDocena} /> · media <Precio centavos={tarifa.precioMediaDocena} />
          </p>
          <div className="mt-2">
            <AccionesTarifa tarifa={tarifa} acciones={acciones} />
          </div>
        </ItemMovil>
      ))}
    </ListaMovil>
  )
}
