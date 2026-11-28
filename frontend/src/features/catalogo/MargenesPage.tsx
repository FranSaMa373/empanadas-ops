import { Outlet, useLocation } from 'react-router'
import { estadoModal } from '../../shared/lib/useCerrarModal'
import { ButtonLink } from '../../shared/ui/Button'
import { EmptyState } from '../../shared/ui/EmptyState'
import { ErrorState } from '../../shared/ui/ErrorState'
import { ListaMovil, ItemMovil } from '../../shared/ui/ListaMovil'
import { PageHeader } from '../../shared/ui/PageHeader'
import { Cargando, Esqueleto } from '../../shared/ui/Skeleton'
import { Cabecera, CabeceraTabla, Celda, Fila, GrupoFilas, Tabla } from '../../shared/ui/Tabla'
import { Tooltip } from '../../shared/ui/Tooltip'
import { IconoAlerta, IconoEditar, IconoMoneda, IconoProductos } from '../../shared/ui/icons'
import { tarifaComun, type MargenProducto } from './catalogoApi'
import { CostoDe, MargenDe, Precio } from './CeldasCatalogo'
import { PestaniasCatalogo } from './PestaniasCatalogo'
import { useMargenes, useTarifas } from './queries'

/** Route /catalogo: what each active empanada sells for and how much it leaves over its cost. */
export function MargenesPage() {
  const margenes = useMargenes()
  const tarifas = useTarifas()
  const { search } = useLocation()
  const comun = tarifas.data ? tarifaComun(tarifas.data) : undefined

  return (
    <>
      <PageHeader
        title="Catálogo"
        description="Precio y margen de cada empanada. El margen es precio menos costo de insumos: los gastos fijos van aparte."
      />
      <PestaniasCatalogo />

      {comun && comun.precioUnidad == null && (
        <div className="mb-4 flex flex-col gap-3 rounded-panel border border-accent/30 bg-accent-wash px-3.5 py-3 text-accent sm:mb-5 sm:flex-row sm:items-center sm:justify-between">
          <p className="flex items-start gap-2.5 text-base">
            <IconoAlerta className="mt-0.5 size-4.5 shrink-0" />
            <span>
              La tarifa <strong>Común</strong> todavía no tiene precio: sin él no hay márgenes ni cotizaciones.
            </span>
          </p>
          <ButtonLink to={`/catalogo/tarifas/${comun.id}/editar`} state={estadoModal} variant="secondary" className="shrink-0">
            <IconoMoneda className="size-4.5" />
            Ponerle precio
          </ButtonLink>
        </div>
      )}

      {margenes.isPending ? (
        <Cargando etiqueta="Cargando márgenes…">
          <Esqueleto className="h-64 w-full" />
        </Cargando>
      ) : margenes.isError ? (
        <ErrorState error={margenes.error} title="No se pudieron cargar los márgenes" onRetry={() => void margenes.refetch()} />
      ) : margenes.data.productos.length === 0 ? (
        <EmptyState
          title="Todavía no hay productos activos"
          icon={<IconoProductos className="size-5" />}
          action={
            <ButtonLink to="/productos/nuevo" state={estadoModal}>
              Crear producto
            </ButtonLink>
          }
        >
          Cada empanada usa la tarifa Común salvo que le asignes otra. Creá un producto y cargale la receta para ver
          cuánto deja.
        </EmptyState>
      ) : (
        <>
          <TablaMargenes lista={margenes.data.productos} search={search} />
          <ListaMargenesMovil lista={margenes.data.productos} search={search} />
        </>
      )}

      {/* /catalogo/productos/:id/tarifa renders its dialog here. */}
      <Outlet />
    </>
  )
}

type ListaProps = { lista: MargenProducto[]; search: string }

function CambiarTarifa({ producto, search }: { producto: MargenProducto; search: string }) {
  return (
    <Tooltip texto="Cambiar tarifa">
      <ButtonLink
        to={{ pathname: `/catalogo/productos/${producto.productoId}/tarifa`, search }}
        state={estadoModal}
        variant="secondary"
        icono
        aria-label={`Cambiar la tarifa de ${producto.nombre}`}
      >
        <IconoEditar className="size-4.5" />
      </ButtonLink>
    </Tooltip>
  )
}

function TablaMargenes({ lista, search }: ListaProps) {
  return (
    <Tabla aria-label="Márgenes por producto" soloEscritorio>
      <CabeceraTabla>
        <Fila>
          <Cabecera lado="principal">Producto</Cabecera>
          <Cabecera>Tarifa</Cabecera>
          <Cabecera>Precio</Cabecera>
          <Cabecera>Costo</Cabecera>
          <Cabecera>Margen</Cabecera>
          <Cabecera>Margen docena</Cabecera>
          <Cabecera>Acciones</Cabecera>
        </Fila>
      </CabeceraTabla>
      {lista.map((producto) => (
        <GrupoFilas key={producto.productoId}>
          <Fila>
            <Celda etiqueta="Producto" lado="principal" className="font-semibold">
              {producto.nombre}
            </Celda>
            <Celda etiqueta="Tarifa">{producto.tarifaNombre}</Celda>
            <Celda etiqueta="Precio">
              <Precio centavos={producto.precioUnidad} />
            </Celda>
            <Celda etiqueta="Costo">
              <CostoDe producto={producto} />
            </Celda>
            <Celda etiqueta="Margen">
              <MargenDe producto={producto} formato="unidad" />
            </Celda>
            <Celda etiqueta="Margen docena">
              <MargenDe producto={producto} formato="docena" />
            </Celda>
            <Celda className="py-1">
              <div className="flex justify-end">
                <CambiarTarifa producto={producto} search={search} />
              </div>
            </Celda>
          </Fila>
        </GrupoFilas>
      ))}
    </Tabla>
  )
}

/** Below 640px: name and margin on one line, tarifa and price on the second. */
function ListaMargenesMovil({ lista, search }: ListaProps) {
  return (
    <ListaMovil aria-label="Márgenes por producto">
      {lista.map((producto) => (
        <ItemMovil key={producto.productoId}>
          <div className="flex items-start justify-between gap-3">
            <p className="min-w-0 font-semibold break-words">{producto.nombre}</p>
            <div className="shrink-0 text-right">
              <MargenDe producto={producto} formato="unidad" />
            </div>
          </div>
          <p className="mt-0.5 text-sm text-soft">
            {producto.tarifaNombre} · <Precio centavos={producto.precioUnidad} /> · costo <CostoDe producto={producto} />
          </p>
          <div className="mt-2">
            <CambiarTarifa producto={producto} search={search} />
          </div>
        </ItemMovil>
      ))}
    </ListaMovil>
  )
}
