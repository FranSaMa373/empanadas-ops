import { useId } from 'react'
import type { ReactNode } from 'react'
import { formatPesos } from '../../shared/lib/dinero'
import { Button } from '../../shared/ui/Button'
import { CuerpoDialog, PieDialog } from '../../shared/ui/Dialog'
import { Field } from '../../shared/ui/Field'
import { Select } from '../../shared/ui/Select'
import { useDialogo } from '../../shared/ui/useDialogo'
import { pagosPorAnio, type Frecuencia } from './finanzasApi'

/** A labelled select over a fixed set of options (category, frequency). */
export function SelectorOpciones<T extends string>({
  label,
  value,
  opciones,
  onChange,
  hint,
}: {
  label: string
  value: T
  opciones: Record<T, string>
  onChange: (valor: T) => void
  hint?: string
}) {
  const id = useId()
  return (
    <div className="space-y-1">
      <label htmlFor={id} className="block text-sm font-semibold">
        {label}
      </label>
      <Select id={id} value={value} onChange={(e) => onChange(e.target.value as T)}>
        {(Object.keys(opciones) as T[]).map((clave) => (
          <option key={clave} value={clave}>
            {opciones[clave]}
          </option>
        ))}
      </Select>
      {hint && <p className="text-sm text-soft">{hint}</p>}
    </div>
  )
}

type CampoMontoProps = {
  label: string
  texto: string
  centavos: number | null
  frecuencia: Frecuencia
  error: string | null
  ayuda: string
  autofocus?: boolean
  onChange: (texto: string) => void
}

/**
 * The amount as it is paid. Once it parses, the hint previews it per week and per month (an
 * approximation of what the backend stores: it rounds once from the yearly total).
 */
export function CampoMonto({ label, texto, centavos, frecuencia, error, ayuda, autofocus, onChange }: CampoMontoProps) {
  const anual = centavos == null ? null : centavos * pagosPorAnio[frecuencia]
  return (
    <Field
      label={label}
      required
      inputMode="decimal"
      autoComplete="off"
      placeholder="90.000"
      data-autofocus={autofocus ? true : undefined}
      value={texto}
      error={error ?? undefined}
      hint={anual == null ? ayuda : `Son unos ${formatPesos(anual / 52)} por semana y ${formatPesos(anual / 12)} por mes.`}
      onChange={(e) => onChange(e.target.value)}
    />
  )
}

/** The date an amount applies from: today by default, never in the future. */
export function CampoVigencia({ value, max, onChange, hint }: { value: string; max: string; onChange: (v: string) => void; hint?: string }) {
  return (
    <Field label="Vigente desde" type="date" required max={max} value={value} hint={hint} onChange={(e) => onChange(e.target.value)} />
  )
}

/** Body with the fields, then Cancelar and the submit button. */
export function CuerpoFormulario({ children, enviando, accion }: { children: ReactNode; enviando: boolean; accion: string }) {
  const { solicitarCierre } = useDialogo()
  return (
    <>
      <CuerpoDialog className="space-y-4">{children}</CuerpoDialog>
      <PieDialog>
        <span />
        <div className="flex flex-col-reverse gap-2 sm:flex-row">
          <Button variant="secondary" onClick={solicitarCierre}>
            Cancelar
          </Button>
          <Button type="submit" disabled={enviando}>
            {enviando ? 'Guardando…' : accion}
          </Button>
        </div>
      </PieDialog>
    </>
  )
}

export const ERROR_MONTO = 'Escribí un monto mayor a cero (ej: 90.000 o 1500,50).'
