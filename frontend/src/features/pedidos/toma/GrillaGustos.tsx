import { cn } from '../../../shared/lib/cn'
import type { ProductoToma } from '../pedidosApi'
import { IconoRestar, IconoSumar } from './iconos'
import { nivelStock, pedidasDe, type Cantidades, type Columna, type NivelStock } from './tomaPedido'

type Props = {
  productos: ProductoToma[]
  cantidades: Cantidades
  /** Many rows per column: rows tighten, targets stay ≥ 48 px. */
  denso: boolean
  onSumar: (producto: ProductoToma, columna: Columna, delta: number) => void
}

// S11 of ajustes-pedidos: plain soft text, orange under a dozen, red when the order goes over it.
const tonoStock: Record<NivelStock['tono'], string> = {
  hay: 'text-soft',
  pocas: 'text-accent',
  sin: 'text-soft',
  pasado: 'text-danger',
}

/**
 * The products as on the paper comanda (S1): two columns of ceil(n/2) rows from 1024px (one list
 * below), Horno and Frita on the same row. S11 of pedidos.md: the grid never runs over what is below
 * it. It takes the height left above the footer and scrolls on its own when the rows do not fit, with
 * the column heads pinned; the total, combo and the next step stay visible below it. It is the
 * order's main input, so its steppers keep big touch targets (S10 of ajustes-pedidos: lighter look).
 */
export function GrillaGustos({ productos, cantidades, denso, onSumar }: Props) {
  const mitad = Math.ceil(productos.length / 2)
  const columnas = [productos.slice(0, mitad), productos.slice(mitad)]
  return (
    <section
      aria-labelledby="h-gustos"
      data-grilla-gustos
      // px-2/-mx-2: room for the 8 px side shade of a row with empanadas inside the scroll box.
      className="-mx-2 min-h-32 flex-1 overflow-y-auto overscroll-contain px-2"
    >
      <h2 id="h-gustos" className="sr-only">
        Gustos: columna Horno (con redondel) y columna Frita
      </h2>
      {/* One list below 1024px: a single pinned head for it. */}
      <Encabezado className="lg:hidden" />
      <div className="grid content-start gap-x-6 lg:grid-cols-2">
        {columnas.map((lista, i) => (
          <div key={i} className="flex flex-col">
            <Encabezado className="max-lg:hidden" />
            {lista.map((p) => (
              <Fila key={p.id} producto={p} cantidades={cantidades} denso={denso} onSumar={onSumar} />
            ))}
          </div>
        ))}
      </div>
    </section>
  )
}

// Phones: the name on its own line, Horno and Frita share the row below it.
const fila = 'grid grid-cols-2 items-center gap-x-2 sm:grid-cols-[minmax(0,1fr)_156px_156px]'
const cabeza = 'text-xs font-semibold'

function Encabezado({ className }: { className: string }) {
  return (
    <div
      aria-hidden="true"
      className={cn(fila, 'sticky top-0 z-[1] border-b border-line-strong bg-panel py-1', className)}
    >
      <span className={cn(cabeza, 'text-soft max-sm:hidden')}>Gusto</span>
      <span className={cn(cabeza, 'text-center text-ink')}>Horno</span>
      <span className={cn(cabeza, 'text-center text-ink')}>Frita</span>
    </div>
  )
}

function Fila({
  producto,
  cantidades,
  denso,
  onSumar,
}: {
  producto: ProductoToma
  cantidades: Cantidades
  denso: boolean
  onSumar: Props['onSumar']
}) {
  const pedidas = pedidasDe(cantidades, producto.id)
  const nivel = nivelStock(producto.stock, pedidas)
  const largo = producto.nombre !== producto.nombreCorto
  return (
    <div
      role="group"
      aria-label={producto.nombre}
      className={cn(
        fila,
        'border-b border-line',
        denso ? 'py-0.5' : 'py-1',
        pedidas > 0 && 'bg-page shadow-[-8px_0_0_var(--color-page),8px_0_0_var(--color-page)]',
      )}
    >
      <div className="min-w-0 max-sm:col-span-2 max-sm:flex max-sm:items-baseline max-sm:gap-2">
        <p className="flex min-w-0 items-baseline gap-1.5">
          <b className={cn('leading-tight font-semibold whitespace-nowrap', denso ? 'text-lg' : 'text-xl')}>
            {producto.nombreCorto}
          </b>
          {largo && <small className="min-w-0 truncate text-xs text-soft">{producto.nombre}</small>}
        </p>
        <p data-stock className={cn('dinero text-xs font-semibold whitespace-nowrap', tonoStock[nivel.tono])}>
          {nivel.texto}
        </p>
      </div>
      <Contador producto={producto} columna="h" valor={cantidades[producto.id]?.h ?? 0} onSumar={onSumar} />
      <Contador producto={producto} columna="f" valor={cantidades[producto.id]?.f ?? 0} onSumar={onSumar} />
    </div>
  )
}

// Touch-first steppers: 48px squares, a wash tone instead of a border.
const botonContador =
  'grid size-12 place-items-center rounded-control bg-wash/70 text-ink transition-colors duration-150 hover:bg-wash active:bg-pastel aria-disabled:cursor-not-allowed aria-disabled:bg-wash/35 aria-disabled:text-soft/60'

function Contador({
  producto,
  columna,
  valor,
  onSumar,
}: {
  producto: ProductoToma
  columna: Columna
  valor: number
  onSumar: Props['onSumar']
}) {
  const horno = columna === 'h'
  const tipo = horno ? 'horno' : 'frita'
  return (
    <div role="group" aria-label={`${producto.nombre} ${tipo}`} className="flex items-center justify-center gap-1">
      <button
        type="button"
        className={botonContador}
        aria-label={`Quitar una de ${producto.nombre} ${tipo}`}
        aria-disabled={valor === 0}
        onClick={() => valor > 0 && onSumar(producto, columna, -1)}
      >
        <IconoRestar className="size-5" />
      </button>
      {/* Circle = AL HORNO (S7, L8): the oven count sits in a circle, the fried one is plain. */}
      <span
        aria-hidden="true"
        className={cn(
          'dinero grid size-11 place-items-center rounded-full text-xl',
          horno ? (valor ? 'border-2 border-ink' : 'border border-line-strong') : 'border-2 border-transparent',
          valor ? 'font-bold' : 'font-normal text-soft',
        )}
      >
        {valor}
      </span>
      <button
        type="button"
        className={botonContador}
        aria-label={`Sumar una de ${producto.nombre} ${tipo}, van ${valor}`}
        onClick={() => onSumar(producto, columna, 1)}
      >
        <IconoSumar className="size-5" />
      </button>
    </div>
  )
}
