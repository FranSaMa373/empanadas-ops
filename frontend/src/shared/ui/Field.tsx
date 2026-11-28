import { useId } from 'react'
import type { ComponentProps } from 'react'
import { IconoAlerta } from './icons'
import { Input } from './Input'

type Props = ComponentProps<'input'> & {
  label: string
  error?: string
  hint?: string
}

export function Field({ label, error, hint, id, ...props }: Props) {
  const autoId = useId()
  const inputId = id ?? autoId
  const describedBy = error ? `${inputId}-error` : hint ? `${inputId}-hint` : undefined

  return (
    <div className="space-y-1">
      <label htmlFor={inputId} className="block text-sm font-semibold text-ink">
        {label}
      </label>

      <Input id={inputId} aria-invalid={error ? true : undefined} aria-describedby={describedBy} {...props} />

      {error ? (
        <p id={`${inputId}-error`} className="flex items-start gap-1 text-sm text-danger">
          <IconoAlerta className="mt-0.5 size-3.5 shrink-0" />
          {error}
        </p>
      ) : hint ? (
        <p id={`${inputId}-hint`} className="text-sm text-soft">
          {hint}
        </p>
      ) : null}
    </div>
  )
}
