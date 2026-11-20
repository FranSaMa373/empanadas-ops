import { useId } from 'react'
import { Link } from 'react-router'
import { formatPesos } from '../../shared/lib/dinero'
import { mensajeDeError } from '../../shared/lib/errores'
import { Alert } from '../../shared/ui/Alert'
import { ButtonLink } from '../../shared/ui/Button'
import { Card } from '../../shared/ui/Card'
import { EmptyState } from '../../shared/ui/EmptyState'
import { ErrorState } from '../../shared/ui/ErrorState'
import { PageHeader } from '../../shared/ui/PageHeader'
import { Select } from '../../shared/ui/Select'
import { Cargando, Esqueleto } from '../../shared/ui/Skeleton'
import { IconoCalendario } from '../../shared/ui/icons'
import type { EquilibrioVista, EscenarioEquilibrio } from './finanzasApi'
import { PestaniasCostosFijos } from './PestaniasCostosFijos'
import { useActualizarDiasAbiertos, useEquilibrio } from './queries'

const docenas = new Intl.NumberFormat('es-AR', { maximumFractionDigits: 1 })

/** "Carne, Humita y Verdura" */
function enumerar(nombres: readonly string[]): string {
  if (nombres.length <= 1) return nombres.join('')
  return `${nombres.slice(0, -1).join(', ')} y ${nombres[nombres.length - 1]}`
}

/** Route /costos-fijos/equilibrio: how many dozens to sell to cover the fixed costs. */
export function EquilibrioPage() {
  const equilibrio = useEquilibrio()

  return (
    <>
      <PageHeader
        title="Costos fijos"
        description="Cuántas docenas tenés que vender para cubrir los costos fijos con el margen de cada empanada."
      />
      <PestaniasCostosFijos />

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
          action={<ButtonLink to="/costos-fijos">Ir a Costos fijos</ButtonLink>}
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

/** The weekly fixed total and the days open, which the per-day figures divide by. */
function Base({ vista }: { vista: EquilibrioVista }) {
  const id = useId()
  const dias = useActualizarDiasAbiertos()
  return (
    <div className="mb-4 grid grid-cols-2 gap-2 sm:mb-5 sm:gap-3 xl:grid-cols-4">
      <div className="min-w-0 rounded-panel border border-line bg-panel p-3 sm:p-4">
        <p className="text-xs font-semibold tracking-wider text-soft uppercase">Fijos por semana</p>
        <p className="dinero mt-1 text-xl font-semibold tracking-tight break-words sm:mt-1.5 sm:text-3xl">
          {formatPesos(vista.semanalFijos)}
        </p>
      </div>
      <div className="min-w-0 rounded-panel border border-line bg-panel p-3 sm:p-4">
        <label htmlFor={id} className="text-xs font-semibold tracking-wider text-soft uppercase">
          Días que abrís por semana
        </label>
        <Select
          id={id}
          className="mt-1"
          value={vista.diasAbiertos}
          disabled={dias.isPending}
          onChange={(e) => {
            dias.reset()
            void dias.mutateAsync(Number(e.target.value)).catch(() => undefined)
          }}
        >
          {[1, 2, 3, 4, 5, 6, 7].map((n) => (
            <option key={n} value={n}>
              {n === 1 ? '1 día' : `${n} días`}
            </option>
          ))}
        </Select>
      </div>
      {dias.isError && <Alert className="col-span-2">{mensajeDeError(dias.error)}</Alert>}
    </div>
  )
}
