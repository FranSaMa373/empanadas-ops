import { useState } from 'react'
import type { FormEvent } from 'react'
import { Link, useNavigate } from 'react-router'
import { formatPesos, parsePesos } from '../../shared/lib/dinero'
import { hoyIso } from '../../shared/lib/fechas'
import { mensajeDeError } from '../../shared/lib/errores'
import { Alert } from '../../shared/ui/Alert'
import { Button } from '../../shared/ui/Button'
import { Card } from '../../shared/ui/Card'
import { EmptyState } from '../../shared/ui/EmptyState'
import { Field } from '../../shared/ui/Field'
import { Input } from '../../shared/ui/Input'
import { PageHeader } from '../../shared/ui/PageHeader'
import { Select } from '../../shared/ui/Select'
import type { Insumo, LineaCompra, UnidadCompra } from './abastecimientoApi'
import { useInsumos, useRegistrarCompra } from './queries'
import { nombreUnidad, unidadesDeCompra } from './unidades'

/** What the person is typing: always strings, converted only on submit. */
type LineaBorrador = {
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

export function NuevaCompraPage() {
  const insumos = useInsumos()

  return (
    <>
      <PageHeader title="Cargar compra" description="Copiá el ticket: un renglón por insumo, con el total que pagaste por ese renglón." />

      {insumos.isPending ? (
        <p className="text-sm text-muted">Cargando insumos…</p>
      ) : insumos.isError ? (
        <Alert>{mensajeDeError(insumos.error)}</Alert>
      ) : insumos.data.length === 0 ? (
        <EmptyState title="Primero hace falta al menos un insumo">
          <Link to="/insumos" className="font-medium text-brand underline">
            Crear insumos
          </Link>
        </EmptyState>
      ) : (
        <FormularioCompra insumos={insumos.data} />
      )}
    </>
  )
}

function FormularioCompra({ insumos }: { insumos: Insumo[] }) {
  const navigate = useNavigate()
  const registrar = useRegistrarCompra()
  const [fecha, setFecha] = useState(hoyIso)
  const [proveedor, setProveedor] = useState('')
  const [lineas, setLineas] = useState<LineaBorrador[]>(() => [lineaVacia()])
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
      await registrar.mutateAsync({ fecha, proveedor: proveedor.trim() || undefined, items })
      navigate('/compras')
    } catch {
      // Rendered from registrar.error below; the form keeps what was typed.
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
        <h2 className="font-semibold">Renglones del ticket</h2>

        {lineas.map((linea, i) => {
          const insumo = porId.get(linea.insumoId)
          const unidades = insumo ? unidadesDeCompra[insumo.unidadBase] : []

          return (
            <fieldset key={linea.clave} className="grid gap-3 border-t border-line pt-4 first-of-type:border-t-0 first-of-type:pt-0 sm:grid-cols-[2fr_1fr_6rem_1.5fr_auto] sm:items-end">
              <legend className="sr-only">Renglón {i + 1}</legend>

              <label className="space-y-1.5">
                <span className="block text-sm font-medium">Insumo</span>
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
                <span className="block text-sm font-medium">Cantidad</span>
                <Input inputMode="decimal" placeholder="1,5" value={linea.cantidad} onChange={(e) => actualizar(linea.clave, { cantidad: e.target.value })} />
              </label>

              <label className="space-y-1.5">
                <span className="block text-sm font-medium">Unidad</span>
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

              <label className="space-y-1.5">
                <span className="block text-sm font-medium">Costo del renglón ($)</span>
                <Input inputMode="decimal" placeholder="10.000" value={linea.costo} onChange={(e) => actualizar(linea.clave, { costo: e.target.value })} />
              </label>

              <Button
                variant="ghost"
                aria-label={`Quitar renglón ${i + 1}`}
                disabled={lineas.length === 1}
                onClick={() => setLineas((actuales) => actuales.filter((l) => l.clave !== linea.clave))}
              >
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
          Agregar renglón
        </Button>
      </Card>

      {(errorLocal || registrar.isError) && <Alert>{errorLocal ?? mensajeDeError(registrar.error)}</Alert>}

      <div className="flex flex-wrap items-center justify-between gap-4">
        <p className="text-lg">
          Total: <span className="font-semibold tabular-nums">{formatPesos(total)}</span>
        </p>
        <div className="flex gap-2">
          <Link to="/compras" className="inline-flex min-h-11 items-center rounded-lg px-4 text-sm font-medium text-muted hover:bg-canvas hover:text-ink">
            Cancelar
          </Link>
          <Button type="submit" disabled={registrar.isPending}>
            {registrar.isPending ? 'Guardando…' : 'Guardar compra'}
          </Button>
        </div>
      </div>
    </form>
  )
}
