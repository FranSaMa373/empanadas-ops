import { useState } from 'react'
import type { FormEvent } from 'react'
import { useNavigate } from 'react-router'
import { formatPesos, parsePesos } from '../../shared/lib/dinero'
import { hoyIso } from '../../shared/lib/fechas'
import { mensajeDeError } from '../../shared/lib/errores'
import { Alert } from '../../shared/ui/Alert'
import { Button, ButtonLink } from '../../shared/ui/Button'
import { Card } from '../../shared/ui/Card'
import { Field } from '../../shared/ui/Field'
import { Input } from '../../shared/ui/Input'
import { Select } from '../../shared/ui/Select'
import { IconoMas, IconoQuitar } from '../../shared/ui/icons'
import type { Insumo, LineaCompra, NuevaCompra, UnidadCompra } from './abastecimientoApi'
import { nombreUnidad, unidadesDeCompra } from './unidades'

/** What the person is typing: always strings, converted only on submit. */
export type LineaBorrador = {
  clave: number
  insumoId: string
  cantidad: string
  unidad: UnidadCompra | ''
  costo: string
}

// A plain counter, not crypto.randomUUID(): that API only exists on HTTPS or
// localhost, and the shop's tablet opens the app over plain HTTP on the LAN.
let siguienteClave = 1
const lineaVacia = (): LineaBorrador => ({ clave: siguienteClave++, insumoId: '', cantidad: '', unidad: '', costo: '' })

/** "1,5" or "1.5" -> 1.5; at most 4 decimals, like the column numeric(18,4). */
function parseCantidad(texto: string): number | null {
  const normalizado = texto.trim().replace(',', '.')
  if (!/^\d+(\.\d{1,4})?$/.test(normalizado)) return null
  const valor = Number(normalizado)
  return valor > 0 ? valor : null
}

type Props = {
  insumos: Insumo[]
  /** Pre-filled values (editing a purchase); a blank form otherwise. */
  inicial?: { fecha: string; proveedor: string; lineas: Omit<LineaBorrador, 'clave'>[] }
  textoGuardar: string
  guardando: boolean
  error: unknown
  onGuardar: (compra: NuevaCompra) => Promise<unknown>
}

export function CompraForm({ insumos, inicial, textoGuardar, guardando, error, onGuardar }: Props) {
  const navigate = useNavigate()
  const [fecha, setFecha] = useState(inicial?.fecha ?? hoyIso())
  const [proveedor, setProveedor] = useState(inicial?.proveedor ?? '')
  const [lineas, setLineas] = useState<LineaBorrador[]>(() =>
    inicial ? inicial.lineas.map((l) => ({ ...l, clave: siguienteClave++ })) : [lineaVacia()],
  )
  const [errorLocal, setErrorLocal] = useState<string | null>(null)

  const porId = new Map(insumos.map((i) => [String(i.id), i]))
  const total = lineas.reduce((suma, l) => suma + (parsePesos(l.costo) ?? 0), 0)

  function actualizar(clave: number, cambios: Partial<LineaBorrador>) {
    setLineas((actuales) => actuales.map((l) => (l.clave === clave ? { ...l, ...cambios } : l)))
  }

  function elegirInsumo(clave: number, insumoId: string) {
    const insumo = porId.get(insumoId)
    // Preselect the most common unit for that supply (kg for grams, l for ml).
    actualizar(clave, { insumoId, unidad: insumo ? unidadesDeCompra[insumo.unidadBase][0] : '' })
  }

  /** Converts the draft into the API shape, or explains the first problem found. */
  function armarItems(): LineaCompra[] | string {
    const items: LineaCompra[] = []
    for (const [i, l] of lineas.entries()) {
      const renglon = `Renglón ${i + 1}`
      if (!l.insumoId || !l.unidad) return `${renglon}: elegí el insumo.`
      const cantidad = parseCantidad(l.cantidad)
      if (cantidad === null) return `${renglon}: la cantidad debe ser mayor a cero, con hasta 4 decimales.`
      const costoCentavos = parsePesos(l.costo)
      if (costoCentavos === null) return `${renglon}: el costo debe ser un monto mayor a cero (ej: 10.000 o 10000,50).`
      items.push({ insumoId: Number(l.insumoId), cantidad, unidad: l.unidad, costoCentavos })
    }
    return items
  }

  async function handleSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    setErrorLocal(null)

    const items = armarItems()
    if (typeof items === 'string') {
      setErrorLocal(items)
      return
    }

    try {
      await onGuardar({ fecha, proveedor: proveedor.trim() || undefined, items })
      navigate('/compras')
    } catch {
      // Rendered from `error` below; the form keeps what was typed.
    }
  }

  const usados = new Set(lineas.map((l) => l.insumoId))

  return (
    <form onSubmit={handleSubmit} className="space-y-6">
      <Card className="grid gap-4 sm:grid-cols-2">
        <Field label="Fecha de la compra" type="date" required max={hoyIso()} value={fecha} onChange={(e) => setFecha(e.target.value)} />
        <Field
          label="Proveedor (opcional)"
          placeholder="Ej: Mayorista Diarco"
          value={proveedor}
          onChange={(e) => setProveedor(e.target.value)}
        />
      </Card>

      <Card className="space-y-4">
        <h2 className="text-xl font-bold">Renglones del ticket</h2>

        {lineas.map((linea, i) => {
          const insumo = porId.get(linea.insumoId)
          const unidades = insumo ? unidadesDeCompra[insumo.unidadBase] : []

          return (
            <fieldset
              key={linea.clave}
              className="grid grid-cols-2 gap-3 border-t border-rule pt-4 first-of-type:border-t-0 first-of-type:pt-0 xl:grid-cols-[minmax(0,2fr)_minmax(0,1fr)_6rem_minmax(0,1.5fr)_auto] xl:items-end"
            >
              <legend className="sr-only">Renglón {i + 1}</legend>

              <label className="col-span-2 space-y-1.5 xl:col-span-1">
                <span className="block text-base font-semibold">Insumo</span>
                <Select value={linea.insumoId} onChange={(e) => elegirInsumo(linea.clave, e.target.value)}>
                  <option value="">Elegí…</option>
                  {insumos.map((op) => (
                    // A supply can appear only once per purchase (backend rule): hide the ones already used.
                    <option key={op.id} value={op.id} disabled={op.id !== Number(linea.insumoId) && usados.has(String(op.id))}>
                      {op.nombre}
                    </option>
                  ))}
                </Select>
              </label>

              <label className="space-y-1.5">
                <span className="block text-base font-semibold">Cantidad</span>
                <Input inputMode="decimal" placeholder="1,5" value={linea.cantidad} onChange={(e) => actualizar(linea.clave, { cantidad: e.target.value })} />
              </label>

              <label className="space-y-1.5">
                <span className="block text-base font-semibold">Unidad</span>
                <Select
                  value={linea.unidad}
                  disabled={!insumo}
                  onChange={(e) => actualizar(linea.clave, { unidad: e.target.value as UnidadCompra })}
                >
                  {!insumo && <option value="">—</option>}
                  {unidades.map((u) => (
                    <option key={u} value={u}>
                      {nombreUnidad[u]}
                    </option>
                  ))}
                </Select>
              </label>

              <label className="col-span-2 space-y-1.5 xl:col-span-1">
                <span className="block text-base font-semibold">Costo del renglón ($)</span>
                <Input inputMode="decimal" placeholder="10.000" value={linea.costo} onChange={(e) => actualizar(linea.clave, { costo: e.target.value })} />
              </label>

              <Button
                variant="ghost"
                className="col-span-2 self-end justify-self-end xl:col-span-1"
                aria-label={`Quitar renglón ${i + 1}`}
                disabled={lineas.length === 1}
                onClick={() => setLineas((actuales) => actuales.filter((l) => l.clave !== linea.clave))}
              >
                <IconoQuitar />
                Quitar
              </Button>
            </fieldset>
          )
        })}

        <Button
          variant="secondary"
          disabled={lineas.length >= insumos.length}
          onClick={() => setLineas((actuales) => [...actuales, lineaVacia()])}
        >
          <IconoMas />
          Agregar renglón
        </Button>
      </Card>

      {(errorLocal || error) && <Alert>{errorLocal ?? mensajeDeError(error)}</Alert>}

      <div className="flex flex-col gap-4 border-t-2 border-ink pt-4 sm:flex-row sm:items-center sm:justify-between">
        <p className="flex items-baseline gap-3 text-lg font-bold">
          Total
          <span className="cifra text-3xl sm:text-4xl">{formatPesos(total)}</span>
        </p>
        <div className="flex flex-col-reverse gap-2 sm:flex-row">
          <ButtonLink to="/compras" variant="ghost">
            Cancelar
          </ButtonLink>
          <Button type="submit" disabled={guardando}>
            {guardando ? 'Guardando…' : textoGuardar}
          </Button>
        </div>
      </div>
    </form>
  )
}
