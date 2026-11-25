import type { ComponentProps, ReactNode } from 'react'
import { cn } from '../../shared/lib/cn'
import { Button, ButtonLink } from '../../shared/ui/Button'
import { Tooltip } from '../../shared/ui/Tooltip'
import { IconoBuscar } from '../../shared/ui/icons'

/*
 * The list toolbar of direction B (artboard 04): search, segmented filter, "Filtros", then the
 * primary action at the right edge; on phones every piece takes the full row. Used by Insumos,
 * Compras and the stock ledgers (Insumos and Productos > Movimientos), and the quiet icon row
 * actions of their tables. Candidates for shared/ui once more screens use them.
 */

/** The toolbar row over a list. */
export function BarraHerramientas({ children }: { children: ReactNode }) {
  return <div className="mb-3 flex flex-wrap items-center gap-2 sm:mb-4 sm:gap-2.5">{children}</div>
}

/** Pushes the primary action to the right edge from 640px; on phones it fills the rest of its row. */
export function AccionPrincipal({ children }: { children: ReactNode }) {
  return <div className="flex flex-1 sm:ml-auto sm:flex-none [&>*]:flex-1 sm:[&>*]:flex-none">{children}</div>
}

type BuscarProps = Omit<ComponentProps<'input'>, 'type'> & {
  /** Accessible name of the field ("Buscar insumo"). */
  etiqueta: string
}

/** A search field with its magnifier inside; the label is for assistive tech only. */
export function CampoBuscar({ etiqueta, className, ...props }: BuscarProps) {
  return (
    <label
      className={cn(
        'flex min-h-9 w-full items-center gap-2 rounded-control border border-line-strong bg-panel px-2.5 text-soft sm:w-72',
        'pointer-coarse:min-h-11 pointer-coarse:px-3',
        'transition-colors duration-150 hover:border-soft',
        'has-[input:focus-visible]:border-accent has-[input:focus-visible]:outline-2 has-[input:focus-visible]:outline-offset-2 has-[input:focus-visible]:outline-focus',
        className,
      )}
    >
      <IconoBuscar className="size-4 shrink-0" />
      <span className="sr-only">{etiqueta}</span>
      <input
        type="search"
        className="min-w-0 flex-1 bg-transparent text-base text-ink pointer-coarse:text-input outline-none placeholder:text-soft focus-visible:outline-none"
        {...props}
      />
    </label>
  )
}

type Opcion<V extends string> = { valor: V; etiqueta: string }

type SegmentadoProps<V extends string> = {
  /** The group's name for assistive tech ("Estado"). */
  leyenda: string
  /** The radios' name; unique on the page. */
  nombre: string
  opciones: readonly Opcion<V>[]
  valor: V
  onCambiar: (valor: V) => void
}

/** A segmented filter: native radios in a fieldset, so arrows move the choice and it reads as a group. */
export function Segmentado<V extends string>({ leyenda, nombre, opciones, valor, onCambiar }: SegmentadoProps<V>) {
  return (
    <fieldset className="m-0 flex w-full gap-0.5 rounded-control border border-line-strong bg-panel p-[3px] sm:inline-flex sm:w-auto">
      <legend className="sr-only">{leyenda}</legend>
      {opciones.map((opcion) => (
        <label key={opcion.valor} className="relative flex-1 sm:flex-none">
          <input
            type="radio"
            name={nombre}
            value={opcion.valor}
            checked={valor === opcion.valor}
            onChange={() => onCambiar(opcion.valor)}
            className="peer absolute inset-0 m-0 cursor-pointer opacity-0"
          />
          <span
            className={cn(
              'flex min-h-7 items-center justify-center rounded-sm px-2.5 text-sm font-medium whitespace-nowrap text-soft',
              'pointer-coarse:min-h-9.5 pointer-coarse:px-3 pointer-coarse:text-base',
              'transition-colors duration-150 peer-hover:text-ink',
              'peer-checked:bg-wash peer-checked:font-semibold peer-checked:text-ink',
              'peer-focus-visible:outline-2 peer-focus-visible:outline-offset-1 peer-focus-visible:outline-focus',
            )}
          >
            {opcion.etiqueta}
          </span>
        </label>
      ))}
    </fieldset>
  )
}

type AccionBase = {
  /** The visible hint (short: "Editar"). */
  pista: string
  /** The accessible name, naming the row ("Editar insumo Harina"). */
  nombre: string
  icono: ReactNode
  peligro?: boolean
}

const claseIcono = (peligro: boolean) =>
  cn('inline-flex', peligro ? 'text-danger' : 'text-soft transition-colors duration-150 group-hover:text-ink')

/** A quiet icon-only row action (borderless, wash on hover) with its tooltip. */
export function AccionFila({
  pista,
  nombre,
  icono,
  peligro = false,
  className,
  ...props
}: AccionBase & Omit<ComponentProps<typeof Button>, 'children' | 'variant' | 'icono'>) {
  return (
    <Tooltip texto={pista}>
      <Button
        variant="ghost"
        icono
        aria-label={nombre}
        className={cn('group', className)}
        {...props}
      >
        <span className={claseIcono(peligro)}>{icono}</span>
      </Button>
    </Tooltip>
  )
}

/** The same, as a link (to a dialog route). */
export function AccionFilaLink({
  pista,
  nombre,
  icono,
  peligro = false,
  className,
  ...props
}: AccionBase & Omit<ComponentProps<typeof ButtonLink>, 'children' | 'variant' | 'icono'>) {
  return (
    <Tooltip texto={pista}>
      <ButtonLink variant="ghost" icono aria-label={nombre} className={cn('group', className)} {...props}>
        <span className={claseIcono(peligro)}>{icono}</span>
      </ButtonLink>
    </Tooltip>
  )
}
