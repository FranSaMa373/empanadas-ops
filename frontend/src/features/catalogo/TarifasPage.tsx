import { Outlet, useLocation } from 'react-router'
import { cn } from '../../shared/lib/cn'
import { mensajeDeError } from '../../shared/lib/errores'
import { estadoModal } from '../../shared/lib/useCerrarModal'
import { useFiltrosUrl } from '../../shared/lib/useFiltrosUrl'
import { Alert } from '../../shared/ui/Alert'
import { Button, ButtonLink } from '../../shared/ui/Button'
import { ErrorState } from '../../shared/ui/ErrorState'
import { ItemMovil, ListaMovil } from '../../shared/ui/ListaMovil'
import { PageHeader } from '../../shared/ui/PageHeader'
import { Cargando, Esqueleto } from '../../shared/ui/Skeleton'
import { Cabecera, CabeceraTabla, Celda, Fila, GrupoFilas, Tabla } from '../../shared/ui/Tabla'
import { Tooltip } from '../../shared/ui/Tooltip'
import { IconoAnular, IconoEditar, IconoMas, IconoOjo, IconoReactivar } from '../../shared/ui/icons'
import type { TarifaVista } from './catalogoApi'
import { Inactiva, Precio } from './CeldasCatalogo'
import { PestaniasCatalogo } from './PestaniasCatalogo'
import { useDesactivarTarifa, useReactivarTarifa, useTarifas } from './queries'

type Acciones = { search: string; ocupado: number | undefined; onActivo: (t: TarifaVista, activar: boolean) => void }

/** Route /catalogo/tarifas: the price lists. Inactive ones are hidden until asked for (?estado=todas). */
export function TarifasPage() {
  const tarifas = useTarifas()
  const { search } = useLocation()
  const { leer, fijar } = useFiltrosUrl()
  const desactivar = useDesactivarTarifa()
  const reactivar = useReactivarTarifa()
  const todas = leer('estado') === 'todas'
  const inactivas = tarifas.data?.filter((t) => !t.activo).length ?? 0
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
        description="Cada tarifa tiene el precio por unidad: la docena es por 12 y la media por 6. Las ofertas se arman como combos."
        actions={nueva}
      />
      <PestaniasCatalogo />
      {error && <Alert className="mb-4">{mensajeDeError(error)}</Alert>}

      {tarifas.isPending ? (
        <Cargando etiqueta="Cargando tarifas…">
          <Esqueleto className="h-40 w-full" />
        </Cargando>
      ) : tarifas.isError ? (
        <ErrorState error={tarifas.error} title="No se pudieron cargar las tarifas" onRetry={() => void tarifas.refetch()} />
      ) : (
        <>
          <div className="mb-3 flex min-h-11 flex-wrap items-center justify-between gap-x-3 gap-y-2">
            <p className="text-sm text-soft">
              <span className="dinero font-semibold text-ink">{lista.length}</span>{' '}
              {lista.length === 1 ? 'tarifa' : 'tarifas'}
              {todas ? '' : lista.length === 1 ? ' activa' : ' activas'}
            </p>
            {(inactivas > 0 || todas) && (
              <Button variant="ghost" onClick={() => fijar('estado', todas ? '' : 'todas', [])}>
                <IconoOjo className="size-4.5" />
                {todas ? 'Ocultar inactivas' : `Ver inactivas (${inactivas})`}
              </Button>
            )}
          </div>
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
    <div className="flex gap-2 sm:justify-end sm:gap-1.5">
      <Tooltip texto="Editar">
        <ButtonLink
          to={{ pathname: `/catalogo/tarifas/${tarifa.id}/editar`, search: acciones.search }}
          state={estadoModal}
          variant="secondary"
          icono
          aria-label={`Editar ${tarifa.nombre}`}
        >
          <IconoEditar className="size-4.5" />
        </ButtonLink>
      </Tooltip>
      {tarifa.comun ? null : tarifa.activo ? (
        <Tooltip texto="Desactivar">
          <Button
            variant="danger-quiet"
            icono
            disabled={ocupado}
            aria-label={`Desactivar ${tarifa.nombre}`}
            onClick={() => acciones.onActivo(tarifa, false)}
          >
            <IconoAnular className="size-4.5" />
          </Button>
        </Tooltip>
      ) : (
        <Tooltip texto="Reactivar">
          <Button
            variant="secondary"
            icono
            disabled={ocupado}
            aria-label={`Reactivar ${tarifa.nombre}`}
            onClick={() => acciones.onActivo(tarifa, true)}
          >
            <IconoReactivar className="size-4.5" />
          </Button>
        </Tooltip>
      )}
    </div>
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
