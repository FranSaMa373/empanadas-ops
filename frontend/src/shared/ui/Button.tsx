import type { ComponentProps } from 'react'
import { Link } from 'react-router'
import { botonClases, type Variant } from './botonClases'

type Props = ComponentProps<'button'> & {
  variant?: Variant
  /** Square icon-only button; give it an aria-label. */
  icono?: boolean
}

export function Button({ variant = 'primary', icono = false, className, type = 'button', ...props }: Props) {
  return <button type={type} className={botonClases(variant, className, icono)} {...props} />
}

type LinkProps = ComponentProps<typeof Link> & {
  variant?: Variant
  icono?: boolean
}

export function ButtonLink({ variant = 'primary', icono = false, className, ...props }: LinkProps) {
  return <Link className={botonClases(variant, className, icono)} {...props} />
}
