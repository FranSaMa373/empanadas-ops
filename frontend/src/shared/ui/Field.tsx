import { useId } from 'react'
import type { ComponentProps } from 'react'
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
    <div className="space-y-1.5">
      <label htmlFor={inputId} className="block text-base font-semibold text-ink">
        {label}
      </label>

      <Input
        id={inputId}
        aria-invalid={error ? true : undefined}
        aria-describedby={describedBy}
        {...props}
      />

      {error ? (
        <p id={`${inputId}-error`} className="text-base text-danger">
          {error}
        </p>
      ) : hint ? (
        <p id={`${inputId}-hint`} className="text-base text-soft">
          {hint}
        </p>
      ) : null}
    </div>
  )
}
