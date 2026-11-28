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

const tonoStock: Record<NivelStock['tono'], string> = {
  mucho: 'text-ok',
  hay: 'text-soft',
  pocas: 'text-accent',
  apagado: 'text-soft',
  pasado: 'text-accent',
}

/**
 * The products as on the paper comanda (S1): two columns of ceil(n/2) rows, Horno and Frita on the
 * same row. S11 of pedidos.md: the grid never runs over what is below it. It takes the height left
 * between the hour row and the footer and scrolls on its own when the rows do not fit, with the
 * column heads pinned; the total, combo and print stay visible below it at any product count.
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
      <div className="grid grid-cols-2 content-start gap-x-6">
        {columnas.map((lista, i) => (
          <div key={i} className="flex flex-col">
            <div aria-hidden="true" className={cn(fila, 'sticky top-0 z-[1] border-b-2 border-ink bg-panel pb-0.5')}>
              <span className="text-[14px] font-semibold tracking-wider text-soft uppercase">Gusto · lo que hay</span>
              <span className="text-center text-[20px] leading-tight font-extrabold">Horno</span>
              <span className="text-center text-[20px] leading-tight font-extrabold">Frita</span>
            </div>
            {lista.map((p) => (
              <Fila key={p.id} producto={p} cantidades={cantidades} denso={denso} onSumar={onSumar} />
            ))}
          </div>
        ))}
      </div>
    </section>
  )
}

const fila = 'grid grid-cols-[minmax(0,1fr)_172px_172px] items-center gap-2'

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
        denso ? 'py-0' : 'min-h-15 py-0.5',
        pedidas > 0 && 'bg-page shadow-[-8px_0_0_var(--color-page),8px_0_0_var(--color-page)]',
      )}
    >
      <div className="min-w-0">
        <p className="flex min-w-0 items-baseline gap-2">
          <b className={cn('leading-tight font-bold whitespace-nowrap', denso ? 'text-[21px]' : 'text-[24px]')}>{producto.nombreCorto}</b>
          {largo && <small className="min-w-0 truncate text-[15px] text-soft">{producto.nombre}</small>}
        </p>
        <p className={cn('dinero text-[15px] font-semibold', tonoStock[nivel.tono])}>{nivel.texto}</p>
      </div>
      <Contador producto={producto} columna="h" valor={cantidades[producto.id]?.h ?? 0} denso={denso} onSumar={onSumar} />
      <Contador producto={producto} columna="f" valor={cantidades[producto.id]?.f ?? 0} denso={denso} onSumar={onSumar} />
    </div>
  )
}

const botonContador =
  'grid place-items-center rounded-control border border-line-strong bg-panel transition-colors duration-150 hover:bg-wash aria-disabled:cursor-not-allowed aria-disabled:opacity-50'

function Contador({
  producto,
  columna,
  valor,
  denso,
  onSumar,
}: {
  producto: ProductoToma
  columna: Columna
  valor: number
  denso: boolean
  onSumar: Props['onSumar']
}) {
  const horno = columna === 'h'
  const tipo = horno ? 'al horno' : 'fritas'
  const una = horno ? 'al horno' : 'frita'
  const tam = denso ? 'size-12' : 'size-14'
  return (
    <div role="group" aria-label={`${producto.nombre} ${tipo}`} className="flex items-center justify-center gap-1">
      <button
        type="button"
        className={cn(botonContador, tam)}
        aria-label={`Quitar una de ${producto.nombre} ${una}`}
        aria-disabled={valor === 0}
        onClick={() => valor > 0 && onSumar(producto, columna, -1)}
      >
        <IconoRestar />
      </button>
      {/* Circle = AL HORNO (S7, L8): the oven count sits in a circle, the fried one is plain. */}
      <span
        aria-hidden="true"
        className={cn(
          'dinero grid place-items-center rounded-full',
          denso ? 'size-11.5 text-[24px]' : 'size-13 text-[26px]',
          horno ? (valor ? 'border-[3px] border-ink' : 'border-2 border-line-strong') : 'border-[3px] border-transparent',
          valor ? 'font-bold' : 'font-normal text-soft',
        )}
      >
        {valor}
      </span>
      <button
        type="button"
        className={cn(botonContador, tam)}
        aria-label={`Sumar una de ${producto.nombre} ${una}, van ${valor}`}
        onClick={() => onSumar(producto, columna, 1)}
      >
        <IconoSumar />
      </button>
    </div>
  )
}
