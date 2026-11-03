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
import { Cargando, Esqueleto } from '../../shared/ui/Skeleton'
import { IconoAlerta, IconoCompras, IconoFlecha, IconoMas, IconoMoneda } from '../../shared/ui/icons'
import { comprasVisibles, formatNumero, gastoPorMes, resumenCompras, ultimosMeses } from '../abastecimiento/comprasVista'
import { useCompras, useInsumos } from '../abastecimiento/queries'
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

/** Owner-only: spending and costs, every figure computed from the purchases and supplies already loaded. */
function TableroDuenio() {
  const compras = useCompras()
  const insumos = useInsumos()

  const cabecera = (
    <PageHeader
      title="Inicio"
      description="Cómo viene el mes: gasto, compras y costos."
      actions={
        <ButtonLink to="/compras/nueva" state={estadoModal}>
          <IconoMas className="size-5" />
          Nueva compra
        </ButtonLink>
      }
    />
  )

  if (compras.isPending || insumos.isPending) {
    return (
      <>
        {cabecera}
        <Cargando etiqueta="Cargando el resumen…">
          <div className="space-y-4">
            <Esqueleto className="h-24 w-full" />
            <Esqueleto className="h-72 w-full" />
          </div>
        </Cargando>
      </>
    )
  }

  if (compras.isError || insumos.isError) {
    return (
      <>
        {cabecera}
        <ErrorState
          error={compras.error ?? insumos.error}
          title="No se pudo cargar el resumen"
          onRetry={() => {
            void compras.refetch()
            void insumos.refetch()
          }}
        />
      </>
    )
  }

  const hoyMes = hoyIso().slice(0, 7)
  const lista = comprasVisibles(compras.data)
  const vigentes = lista.filter((v) => !v.compra.anulada)
  const resumen = resumenCompras(lista, hoyMes)
  const sinCosto = insumos.data.filter((i) => i.costoUnitario == null).length
  const meses = gastoPorMes(
    vigentes.map((v) => v.compra),
    ultimosMeses(hoyMes, 6),
  )
  const ultimas = vigentes.slice(0, 5)

  return (
    <>
      {cabecera}

      <GrillaKpis columnas={3}>
        <Kpi
          etiqueta="Gasto del mes"
          valor={formatPesos(resumen.gastadoMes)}
          icono={<IconoMoneda className="size-5" />}
          detalle="Compras vigentes de este mes"
        />
        <Kpi
          etiqueta="Compras del mes"
          valor={String(resumen.comprasMes)}
          icono={<IconoCompras className="size-5" />}
          detalle="Sin contar las anuladas"
        />
        <Kpi
          etiqueta="Insumos sin costo"
          valor={String(sinCosto)}
          icono={<IconoAlerta className="size-5" />}
          detalle={sinCosto === 0 ? 'Todos tienen costo cargado' : 'Todavía no tienen una compra'}
        />
      </GrillaKpis>

      <div className="grid gap-4 xl:grid-cols-[minmax(0,3fr)_minmax(0,2fr)]">
        <section aria-labelledby="titulo-gasto" className="rounded-panel border border-line bg-panel p-4 shadow-panel sm:p-5">
          <h2 id="titulo-gasto" className="text-lg font-semibold">
            Gasto por mes
          </h2>
          <p className="mb-3 text-xs text-soft">Últimos 6 meses, compras vigentes.</p>
          {vigentes.length === 0 ? (
            <p className="py-10 text-center text-sm text-soft">Todavía no hay compras para graficar.</p>
          ) : (
            <GraficoGastoMensual datos={meses} />
          )}
        </section>

        <section aria-labelledby="titulo-ultimas" className="rounded-panel border border-line bg-panel p-4 shadow-panel sm:p-5">
          <div className="mb-2 flex items-baseline justify-between gap-3">
            <h2 id="titulo-ultimas" className="text-lg font-semibold">
              Últimas compras
            </h2>
            <Link to="/compras" className="inline-flex min-h-10 items-center gap-1 text-sm font-semibold text-accent hover:underline">
              Ver todas
              <IconoFlecha className="size-4" />
            </Link>
          </div>

          {ultimas.length === 0 ? (
            <p className="py-10 text-center text-sm text-soft">Todavía no hay compras cargadas.</p>
          ) : (
            <ul className="divide-y divide-line">
              {ultimas.map(({ compra, numero }) => (
                <li key={compra.id} className="flex items-baseline justify-between gap-4 py-3">
                  <span className="min-w-0">
                    <span className="block truncate font-medium">{compra.proveedor ?? 'Sin proveedor'}</span>
                    <span className="dinero block text-xs text-soft">
                      N.º {formatNumero(numero)} · {formatFecha(compra.fecha)}
                    </span>
                  </span>
                  <span className="dinero shrink-0 font-semibold">{formatPesos(compra.totalCentavos)}</span>
                </li>
              ))}
            </ul>
          )}
        </section>
      </div>
    </>
  )
}
