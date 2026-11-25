import { Link } from 'react-router'
import { formatPesos } from '../../shared/lib/dinero'
import { ButtonLink } from '../../shared/ui/Button'
import { Card } from '../../shared/ui/Card'
import { EmptyState } from '../../shared/ui/EmptyState'
import { ErrorState } from '../../shared/ui/ErrorState'
import { PageHeader } from '../../shared/ui/PageHeader'
import { Cargando, Esqueleto } from '../../shared/ui/Skeleton'
import { GrillaKpis, Kpi } from '../../shared/ui/Kpi'
import { IconoCalendario, IconoMoneda, IconoReloj } from '../../shared/ui/icons'
import type { EquilibrioVista, EscenarioEquilibrio } from './finanzasApi'
import { PestaniasFinanzas } from './PestaniasFinanzas'
import { useEquilibrio } from './queries'

const docenas = new Intl.NumberFormat('es-AR', { maximumFractionDigits: 1 })

/** "Carne, Humita y Verdura" */
function enumerar(nombres: readonly string[]): string {
  if (nombres.length <= 1) return nombres.join('')
  return `${nombres.slice(0, -1).join(', ')} y ${nombres[nombres.length - 1]}`
}

/**
 * Route /finanzas/equilibrio (S14: Finanzas > Equilibrio): how many dozens to sell to cover the
 * fixed costs. The costs are edited in Configuración (S9); the days open are derived from the
 * week's opening hours (S15, Configuración > Negocio). Here both are only read.
 */
export function EquilibrioPage() {
  const equilibrio = useEquilibrio()

  return (
    <>
      <PageHeader
        title="Finanzas"
      />
      <PestaniasFinanzas />

      {equilibrio.isPending ? (
        <Cargando etiqueta="Calculando el equilibrio…">
          <Esqueleto className="mb-4 h-24 w-full" />
          <Esqueleto className="h-40 w-full" />
        </Cargando>
      ) : equilibrio.isError ? (
        <ErrorState error={equilibrio.error} title="No se pudo calcular el equilibrio" onRetry={() => void equilibrio.refetch()} />
      ) : (
        <Equilibrio vista={equilibrio.data} />
      )}
    </>
  )
}

function Equilibrio({ vista }: { vista: EquilibrioVista }) {
  if (vista.semanalFijos === 0) {
    return (
      <>
        <Base vista={vista} />
        <EmptyState
          title="Sin costos fijos no hay nada que cubrir"
          icon={<IconoCalendario className="size-5" />}
          action={<ButtonLink to="/configuracion/costos-fijos">Ir a Costos fijos</ButtonLink>}
        >
          Alquiler, luz, sueldos: lo que pagás vendas o no.
        </EmptyState>
      </>
    )
  }
  return (
    <>
      <Base vista={vista} />
      <Card className="space-y-2">
        <h2 className="text-sm font-medium text-soft">Para cubrir los costos fijos</h2>
        {vista.minimo ? (
          <Rango minimo={vista.minimo} maximo={vista.maximo} porDia={vista.diasAbiertos > 0} />
        ) : (
          <p className="text-base font-semibold">Ninguna empanada deja margen todavía.</p>
        )}
        {vista.noCubren.length > 0 && (
          <p className="text-sm">
            Con <strong>{enumerar(vista.noCubren)}</strong> no se cubre nunca: {vista.noCubren.length === 1 ? 'deja' : 'dejan'}{' '}
            $0 o menos por empanada.
          </p>
        )}
        {vista.sinMargen.length > 0 && (
          <p className="text-sm text-soft">
            Sin costo o sin precio, no entran: {enumerar(vista.sinMargen)}.{' '}
            <Link to="/catalogo" className="font-semibold text-accent underline">
              Revisalos en Catálogo
            </Link>
          </p>
        )}
        <p className="text-xs text-soft">Estimación: supone un solo gusto.</p>
      </Card>
    </>
  )
}

type PropsRango = { minimo: EscenarioEquilibrio; maximo?: EscenarioEquilibrio; porDia: boolean }

/**
 * "Entre X y Y docenas por día", then per week, each end naming the product it comes from. With no
 * day open in the week's hours (S15) there is no per-day figure: the range is per week only.
 */
function Rango({ minimo, maximo, porDia }: PropsRango) {
  const unico = maximo != null && maximo.docenasDia === minimo.docenasDia && maximo.docenasSemana === minimo.docenasSemana
  if (!porDia) return <RangoSemanal minimo={minimo} maximo={unico ? undefined : maximo} />
  const dia = (e: EscenarioEquilibrio) => <span className="dinero">{docenas.format(e.docenasDia ?? 0)}</span>
  const semana = (e: EscenarioEquilibrio) => <span className="dinero">{docenas.format(e.docenasSemana)}</span>
  return (
    <>
      <p className="text-lg font-semibold tracking-tight sm:text-xl">
        {!maximo ? (
          <>Al menos {dia(minimo)} docenas por día</>
        ) : unico ? (
          <>{dia(minimo)} docenas por día</>
        ) : (
          <>
            Entre {dia(minimo)} y {dia(maximo)} docenas por día
          </>
        )}
      </p>
      <p className="text-sm">
        {!maximo || unico ? (
          <>Son {semana(minimo)} docenas por semana.</>
        ) : (
          <>
            Entre {semana(minimo)} y {semana(maximo)} docenas por semana.
          </>
        )}
      </p>
      <ul className="divide-y divide-line border-y border-line text-sm">
        <Escenario escenario={minimo} />
        {maximo && !unico && <Escenario escenario={maximo} />}
      </ul>
    </>
  )
}

function Escenario({ escenario }: { escenario: EscenarioEquilibrio }) {
  return (
    <li className="py-1.5">
      <span className="dinero font-semibold">{docenas.format(escenario.docenasDia ?? 0)}</span> por día si todo fuera{' '}
      <strong>{escenario.producto}</strong>
      {escenario.margenUnidad != null && (
        <span className="text-soft">
          {' '}
          (deja <span className="dinero">{formatPesos(escenario.margenUnidad)}</span> por empanada)
        </span>
      )}
    </li>
  )
}

/** Only per week: the week's hours have no day open, so there is nothing to divide by. */
function RangoSemanal({ minimo, maximo }: { minimo: EscenarioEquilibrio; maximo?: EscenarioEquilibrio }) {
  const semana = (e: EscenarioEquilibrio) => <span className="dinero">{docenas.format(e.docenasSemana)}</span>
  return (
    <>
      <p className="text-lg font-semibold tracking-tight sm:text-xl">
        {maximo ? (
          <>
            Entre {semana(minimo)} y {semana(maximo)} docenas por semana
          </>
        ) : (
          <>Al menos {semana(minimo)} docenas por semana</>
        )}
      </p>
      <p className="text-sm text-soft">
        Sin días abiertos en la jornada.{' '}
        <Link to="/configuracion" className="font-semibold text-accent underline">
          Cargá los horarios en Configuración › Negocio
        </Link>
      </p>
    </>
  )
}

/** The weekly fixed total and the days open (read only: costs in Configuración, days from the week's hours). */
function Base({ vista }: { vista: EquilibrioVista }) {
  return (
    <GrillaKpis>
      <Kpi
        etiqueta="Fijos por semana"
        valor={formatPesos(vista.semanalFijos)}
        icono={<IconoMoneda className="size-4.5" />}
        detalle={
          <Link to="/configuracion/costos-fijos" className="font-semibold text-accent underline">
            Ver en Configuración
          </Link>
        }
      />
      <Kpi
        etiqueta="Días que abre por semana"
        valor={String(vista.diasAbiertos)}
        icono={<IconoReloj className="size-4.5" />}
        detalle={
          <>
            Según la jornada ·{' '}
            <Link to="/configuracion" aria-label="Cambiar en Configuración › Negocio" className="font-semibold text-accent underline">
              Cambiar
            </Link>
          </>
        }
      />
    </GrillaKpis>
  )
}
