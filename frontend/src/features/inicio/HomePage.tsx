import { Link } from 'react-router'
import type { Me } from '../../api/client'
import { formatPesos } from '../../shared/lib/dinero'
import { formatFecha, hoyIso } from '../../shared/lib/fechas'
import { estadoModal } from '../../shared/lib/useCerrarModal'
import { ButtonLink } from '../../shared/ui/Button'
import { EmptyState } from '../../shared/ui/EmptyState'
import { ErrorState } from '../../shared/ui/ErrorState'
import { GrillaKpis, Kpi } from '../../shared/ui/Kpi'
import { PageHeader } from '../../shared/ui/PageHeader'
import { MarcaEjemplo } from '../../shared/ui/MarcaEjemplo'
import { Cargando, Esqueleto } from '../../shared/ui/Skeleton'
import { IconoAlerta, IconoCompras, IconoFlecha, IconoMas, IconoMoneda } from '../../shared/ui/icons'
import { formatNumero } from '../abastecimiento/comprasVista'
import { useCompras, useInsumos } from '../abastecimiento/queries'
import { ejemploGastoPorMes, ejemploKpisInicio } from './datosDeEjemplo'
import { GraficoGastoMensual } from './GraficoGastoMensual'

type Props = {
  usuario: Me
}

export function HomePage({ usuario }: Props) {
  if (usuario.rol !== 'DUENIO') {
    return (
      <>
        <PageHeader title="Inicio" description={`Hola, ${usuario.nombre}. Acá va a vivir el tablero de pedidos.`} />
        <EmptyState title="Todavía no hay pedidos para mostrar">Cuando se empiecen a cargar pedidos, los vas a ver acá.</EmptyState>
      </>
    )
  }
  return <TableroDuenio />
}

/**
 * Owner-only. The KPIs and the chart are TEMPORARY example figures (labelled
 * "Datos de ejemplo", see datosDeEjemplo.ts) until a metrics endpoint exists;
 * "Últimas compras" is real data from the API.
 */
function TableroDuenio() {
  const ejemplo = ejemploKpisInicio
  // Real data: the supplies list is small and already cached by the Insumos screen.
  const insumos = useInsumos()
  const insumosSinCosto = insumos.data?.filter((i) => i.costoUnitario == null).length
  const meses = ejemploGastoPorMes(hoyIso().slice(0, 7))

  return (
    <>
      <PageHeader
        title="Inicio"
        description="Cómo viene el mes: gasto, compras y costos."
        actions={
          <ButtonLink to="/compras/nueva" state={estadoModal}>
            <IconoMas className="size-4" />
            Nueva compra
          </ButtonLink>
        }
      />

      <GrillaKpis columnas={3}>
        <Kpi
          etiqueta="Gasto del mes"
          valor={formatPesos(ejemplo.gastoMesCentavos)}
          icono={<IconoMoneda className="size-4.5" />}
          detalle="Compras vigentes de este mes"
          ejemplo
        />
        <Kpi
          etiqueta="Compras del mes"
          valor={String(ejemplo.comprasMes)}
          icono={<IconoCompras className="size-4.5" />}
          detalle="Sin contar las anuladas"
          ejemplo
        />
        <Kpi
          etiqueta="Insumos sin costo"
          valor={insumosSinCosto == null ? '—' : String(insumosSinCosto)}
          icono={<IconoAlerta className="size-4.5" />}
          detalle={insumosSinCosto == null ? 'No se pudo calcular' : 'Todavía no tienen una compra'}
        />
      </GrillaKpis>

      <div className="grid gap-3 xl:grid-cols-[minmax(0,3fr)_minmax(0,2fr)]">
        <section aria-labelledby="titulo-gasto" className="min-w-0 rounded-panel border border-line bg-panel p-3 sm:p-4">
          <div className="flex flex-wrap items-center justify-between gap-x-3 gap-y-1">
            <h2 id="titulo-gasto" className="text-lg font-semibold">
              Gasto por mes
            </h2>
            <MarcaEjemplo />
          </div>
          <p className="mb-2 text-sm text-soft">Últimos 6 meses, compras vigentes.</p>
          <GraficoGastoMensual datos={meses} />
        </section>

        <UltimasCompras />
      </div>
    </>
  )
}

/** The 5 latest current purchases, straight from the API (real data). */
function UltimasCompras() {
  const compras = useCompras({ estado: 'VIGENTES' }, 0, 5)

  return (
    <section aria-labelledby="titulo-ultimas" className="min-w-0 rounded-panel border border-line bg-panel p-3 sm:p-4">
      <div className="mb-1 flex items-center justify-between gap-3">
        <h2 id="titulo-ultimas" className="text-lg font-semibold">
          Últimas compras
        </h2>
        <Link
          to="/compras"
          className="-mr-1 inline-flex min-h-11 items-center gap-1 rounded-control px-1 text-sm font-semibold text-accent hover:text-bordo hover:underline sm:min-h-9"
        >
          Ver todas
          <IconoFlecha className="size-3.5" />
        </Link>
      </div>

      {compras.isPending ? (
        <Cargando etiqueta="Cargando las últimas compras…">
          <div className="space-y-2 py-2">
            <Esqueleto className="h-9 w-full" />
            <Esqueleto className="h-9 w-full" />
            <Esqueleto className="h-9 w-full" />
          </div>
        </Cargando>
      ) : compras.isError ? (
        <ErrorState error={compras.error} title="No se pudieron cargar las compras" onRetry={() => void compras.refetch()} />
      ) : compras.data.contenido.length === 0 ? (
        <p className="py-8 text-center text-sm text-soft">Todavía no hay compras cargadas.</p>
      ) : (
        <ul className="divide-y divide-line">
          {compras.data.contenido.map((compra) => (
            <li key={compra.id} className="flex items-baseline justify-between gap-3 py-2.5">
              <span className="min-w-0">
                <span className="block truncate font-medium">{compra.proveedor ?? 'Sin proveedor'}</span>
                <span className="dinero block text-sm text-soft">
                  N.º {formatNumero(compra.codigo)} · {formatFecha(compra.fecha)}
                </span>
              </span>
              <span className="dinero shrink-0 font-semibold">{formatPesos(compra.totalCentavos)}</span>
            </li>
          ))}
        </ul>
      )}
    </section>
  )
}
