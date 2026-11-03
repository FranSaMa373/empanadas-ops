import type { ComponentProps } from 'react'
import { Link } from 'react-router'
import { botonClases, type Variant } from './botonClases'

type Props = ComponentProps<'button'> & {
  variant?: Variant
}

export function Button({ variant = 'primary', className, type = 'button', ...props }: Props) {
  return <button type={type} className={botonClases(variant, className)} {...props} />
}

type LinkProps = ComponentProps<typeof Link> & {
  variant?: Variant
}

export function ButtonLink({ variant = 'primary', className, ...props }: LinkProps) {
  return <Link className={botonClases(variant, className)} {...props} />
}
