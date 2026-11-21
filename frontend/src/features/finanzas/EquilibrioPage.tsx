import { Link } from 'react-router'
import { formatPesos } from '../../shared/lib/dinero'
import { ButtonLink } from '../../shared/ui/Button'
import { Card } from '../../shared/ui/Card'
import { EmptyState } from '../../shared/ui/EmptyState'
import { ErrorState } from '../../shared/ui/ErrorState'
import { PageHeader } from '../../shared/ui/PageHeader'
import { Cargando, Esqueleto } from '../../shared/ui/Skeleton'
import { IconoCalendario } from '../../shared/ui/icons'
import type { EquilibrioVista, EscenarioEquilibrio } from './finanzasApi'
import { useEquilibrio } from './queries'

const docenas = new Intl.NumberFormat('es-AR', { maximumFractionDigits: 1 })

/** "Carne, Humita y Verdura" */
function enumerar(nombres: readonly string[]): string {
  if (nombres.length <= 1) return nombres.join('')
  return `${nombres.slice(0, -1).join(', ')} y ${nombres[nombres.length - 1]}`
}

/**
 * Route /equilibrio (Gestión > Equilibrio): how many dozens to sell to cover the fixed costs. The
 * costs and the days open are edited in Configuración (S9); here they are only read.
 */
export function EquilibrioPage() {
  const equilibrio = useEquilibrio()

  return (
    <>
      <PageHeader
        title="Equilibrio"
        description="Cuántas docenas tenés que vender para cubrir los costos fijos con el margen de cada empanada."
      />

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
          icon={<IconoCalendario className="size-7" />}
          action={<ButtonLink to="/configuracion/costos-fijos">Ir a Costos fijos</ButtonLink>}
        >
          Cargá el alquiler, la luz, los sueldos y lo demás que pagás vendas o no, y acá vas a ver cuántas docenas por
          día necesitás para no perder.
        </EmptyState>
      </>
    )
  }
  return (
    <>
      <Base vista={vista} />
      <Card className="space-y-3">
        {vista.minimo ? (
          <Rango minimo={vista.minimo} maximo={vista.maximo} />
        ) : (
          <p className="text-lg font-semibold">Ninguna empanada deja margen todavía: no se puede calcular.</p>
        )}
        {vista.noCubren.length > 0 && (
          <p className="text-base">
            Con <strong>{enumerar(vista.noCubren)}</strong> no se cubre nunca: {vista.noCubren.length === 1 ? 'deja' : 'dejan'}{' '}
            $0 o menos por empanada.
          </p>
        )}
        {vista.sinMargen.length > 0 && (
          <p className="text-base text-soft">
            Sin costo o sin precio, no entran: {enumerar(vista.sinMargen)}.{' '}
            <Link to="/catalogo" className="font-semibold text-accent underline">
              Revisalos en Catálogo
            </Link>
          </p>
        )}
        <p className="text-sm text-soft">
          Es una estimación: supone que vendés un solo gusto. Cuando haya ventas, se va a calcular con la mezcla real de
          lo que se vende.
        </p>
      </Card>
    </>
  )
}

/** "Entre X y Y docenas por día", then per week, each end naming the product it comes from. */
function Rango({ minimo, maximo }: { minimo: EscenarioEquilibrio; maximo?: EscenarioEquilibrio }) {
  const unico = maximo != null && maximo.docenasDia === minimo.docenasDia && maximo.docenasSemana === minimo.docenasSemana
  const dia = (e: EscenarioEquilibrio) => <span className="dinero">{docenas.format(e.docenasDia)}</span>
  const semana = (e: EscenarioEquilibrio) => <span className="dinero">{docenas.format(e.docenasSemana)}</span>
  return (
    <>
      <p className="text-xl font-semibold tracking-tight sm:text-2xl">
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
      <p className="text-base">
        {!maximo || unico ? (
          <>Son {semana(minimo)} docenas por semana.</>
        ) : (
          <>
            Entre {semana(minimo)} y {semana(maximo)} docenas por semana.
          </>
        )}
      </p>
      <ul className="space-y-1 text-base">
        <Escenario escenario={minimo} />
        {maximo && !unico && <Escenario escenario={maximo} />}
      </ul>
    </>
  )
}

function Escenario({ escenario }: { escenario: EscenarioEquilibrio }) {
  return (
    <li>
      <span className="dinero font-semibold">{docenas.format(escenario.docenasDia)}</span> por día si todo fuera{' '}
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

/** The weekly fixed total and the days open (read only: they change in Configuración). */
function Base({ vista }: { vista: EquilibrioVista }) {
  return (
    <div className="mb-4 grid grid-cols-2 gap-2 sm:mb-5 sm:gap-3 xl:grid-cols-4">
      <div className="min-w-0 rounded-panel border border-line bg-panel p-3 sm:p-4">
        <p className="text-xs font-semibold tracking-wider text-soft uppercase">Fijos por semana</p>
        <p className="dinero mt-1 text-xl font-semibold tracking-tight break-words sm:mt-1.5 sm:text-3xl">
          {formatPesos(vista.semanalFijos)}
        </p>
        <Link to="/configuracion/costos-fijos" className="mt-1 inline-block text-sm font-semibold text-accent underline">
          Ver en Configuración
        </Link>
      </div>
      <div className="min-w-0 rounded-panel border border-line bg-panel p-3 sm:p-4">
        <p className="text-xs font-semibold tracking-wider text-soft uppercase">Días que abrís por semana</p>
        <p className="dinero mt-1 text-xl font-semibold tracking-tight sm:mt-1.5 sm:text-3xl">
          {vista.diasAbiertos === 1 ? '1 día' : `${vista.diasAbiertos} días`}
        </p>
        <Link to="/configuracion" className="mt-1 inline-block text-sm font-semibold text-accent underline">
          Cambiar en Configuración
        </Link>
      </div>
    </div>
  )
}
