import type { ComponentProps } from 'react'
import { cn } from '../../shared/lib/cn'
import { Field } from '../../shared/ui/Field'
import { IconoCheck } from '../../shared/ui/icons'
import { pistasContrasenia, REGLA_CONTRASENIA } from './reglas'

type Props = Omit<ComponentProps<typeof Field>, 'type' | 'hint' | 'value' | 'onChange'> & {
  value: string
  onChange: (valor: string) => void
}

/**
 * A new password (S3): the rule as the hint, and under it three live checks that tick as they are
 * met. A guide only: the server's 400 names what is missing and the form shows it.
 */
export function CampoContrasenia({ value, onChange, error, ...props }: Props) {
  const pistas = pistasContrasenia(value)
  return (
    <div className="space-y-1.5">
      <Field
        type="password"
        autoComplete="new-password"
        spellCheck={false}
        hint={REGLA_CONTRASENIA}
        error={error}
        value={value}
        onChange={(e) => onChange(e.target.value)}
        {...props}
      />
      <ul aria-label="Lo que pide la contraseña" className="flex flex-wrap gap-x-3 gap-y-1 text-xs">
        {pistas.map((p) => (
          <li key={p.texto} className={cn('inline-flex items-center gap-1', p.cumple ? 'font-semibold text-ok' : 'text-soft')}>
            {p.cumple ? (
              <IconoCheck className="size-3.5" />
            ) : (
              <span aria-hidden="true" className="inline-block size-1.5 rounded-full shadow-[inset_0_0_0_1.5px_currentColor]" />
            )}
            {p.texto}
            <span className="sr-only">{p.cumple ? ': cumple' : ': falta'}</span>
          </li>
        ))}
      </ul>
    </div>
  )
}
