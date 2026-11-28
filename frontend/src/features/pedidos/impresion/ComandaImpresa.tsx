import type { CSSProperties } from 'react'
import { formatPesos } from '../../../shared/lib/dinero'
import type { Comanda, FilaComanda, Pedido } from '../pedidosApi'

/**
 * The printed comanda (S2, S10, artboard 06): two 80 mm copies laid out like the shop's paper one.
 * The grid is the preprinted comanda: every product with its H (horno) and F (frita) column, oven
 * quantities circled, fried plain, blank cells for what was not ordered. Styles: `.cmd-*` in index.css.
 */
export function ComandaImpresa({ comanda }: { comanda: Comanda }) {
  return (
    <>
      <CopiaLocal comanda={comanda} />
      <CopiaCocina comanda={comanda} />
    </>
  )
}

/** Short names fit in 12 characters (D6); a longer one is a product without a short name. */
const LARGO_CORTO = 12

/**
 * At most two lines inside the cell, cut with "…", so a long name never runs into the H cell; a
 * name without short name also gets a smaller font. Inline: index.css (`.cmd-*`) is shared.
 */
function estiloGusto(nombre: string): CSSProperties {
  return {
    display: '-webkit-box',
    WebkitBoxOrient: 'vertical',
    WebkitLineClamp: 2,
    overflow: 'hidden',
    overflowWrap: 'anywhere',
    textOverflow: 'ellipsis',
    fontSize: nombre.length > LARGO_CORTO ? '11px' : undefined,
  }
}

function Tabla({ filas }: { filas: FilaComanda[] }) {
  return (
    <table className="cmd-tab">
      <colgroup>
        <col />
        <col className="cmd-col-hf" />
        <col className="cmd-col-hf" />
      </colgroup>
      <thead>
        <tr>
          <th scope="col">Gusto</th>
          <th scope="col">H</th>
          <th scope="col">F</th>
        </tr>
      </thead>
      <tbody>
        {filas.map((f) => (
          <tr key={f.productoId}>
            <td className="cmd-g">
              <span style={estiloGusto(f.nombreCorto)}>{f.nombreCorto}</span>
            </td>
            <td className="cmd-c">
              {f.horno > 0 && (
                <span className="cmd-o" aria-label={`${f.horno} al horno`}>
                  {f.horno}
                </span>
              )}
            </td>
            <td className="cmd-c">{f.frita > 0 && <span aria-label={`${f.frita} fritas`}>{f.frita}</span>}</td>
          </tr>
        ))}
      </tbody>
    </table>
  )
}

/** Two columns: the first ceil(n/2) products top-down, then the rest, as on the paper. */
function Grilla({ grilla }: { grilla: FilaComanda[] }) {
  const mitad = Math.ceil(grilla.length / 2)
  return (
    <div className="cmd-grilla">
      <Tabla filas={grilla.slice(0, mitad)} />
      <Tabla filas={grilla.slice(mitad)} />
    </div>
  )
}

function Cabeza({ pedido, copia, cocina }: { pedido: Pedido; copia: string; cocina?: boolean }) {
  return (
    <>
      <span className={cocina ? 'cmd-copia cmd-copia-coc' : 'cmd-copia'}>{copia}</span>
      <div className="cmd-hora">
        {pedido.retiraA ? (
          <>
            <small>RETIRA</small>
            <strong>{pedido.retiraA}</strong>
          </>
        ) : (
          <>
            <small>SIN HORA</small>
            <strong className="cmd-mostrador">MOSTRADOR</strong>
          </>
        )}
      </div>
      <p className="cmd-cab">
        N° {pedido.numero} · {pedido.nombre || 'Sin nombre'}
      </p>
    </>
  )
}

/** "20/11" from "2026-11-20". */
function diaMes(fecha: string): string {
  const [, mes, dia] = fecha.split('-')
  return `${dia}/${mes}`
}

function detalleCombo(pedido: Pedido): string {
  if (pedido.combos.length === 0) {
    return pedido.usarCombos ? 'Sin combo' : 'Por unidad (sin combo)'
  }
  const nombres = pedido.combos.map((c) => (c.veces > 1 ? `${c.nombre} ×${c.veces}` : c.nombre)).join(' + ')
  return `${nombres} · ahorra ${formatPesos(pedido.ahorro)} (por unidad ${formatPesos(pedido.totalPorUnidad)})`
}

function CopiaLocal({ comanda: { pedido, grilla } }: { comanda: Comanda }) {
  const n = pedido.cantidadEmpanadas
  return (
    <article className="cmd-ticket" aria-label={`Copia local del pedido ${pedido.numero}`}>
      <Cabeza pedido={pedido} copia="COPIA LOCAL" />
      <p className="cmd-meta">
        {pedido.telefono ? `Tel. ${pedido.telefono} · ` : ''}
        {diaMes(pedido.fecha)} · tomado {pedido.horaPedido}
      </p>
      <Grilla grilla={grilla} />
      <hr className="cmd-sep" />
      <p className="cmd-fila cmd-tot">
        <span>
          {n} empanada{n === 1 ? '' : 's'} · TOTAL
        </span>
        <span>{formatPesos(pedido.total)}</span>
      </p>
      <p className="cmd-des">{detalleCombo(pedido)}</p>
      <p className="cmd-cobro">{pedido.pago === 'PAGADO' ? 'PAGADO' : 'A COBRAR AL RETIRAR'}</p>
      <p className="cmd-corte">corte</p>
    </article>
  )
}

/** Cocina: only time, number and name, the big grid and the count (L11). */
function CopiaCocina({ comanda: { pedido, grilla } }: { comanda: Comanda }) {
  const n = pedido.cantidadEmpanadas
  return (
    <article className="cmd-ticket cmd-coc" aria-label={`Copia cocina del pedido ${pedido.numero}`}>
      <Cabeza pedido={pedido} copia="COCINA" cocina />
      <Grilla grilla={grilla} />
      <p className="cmd-cant">
        {n} empanada{n === 1 ? '' : 's'}
      </p>
      <p className="cmd-corte">corte</p>
    </article>
  )
}
