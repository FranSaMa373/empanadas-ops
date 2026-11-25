import { useId, useState } from 'react'
import type { FormEvent } from 'react'
import { formatPesos } from '../../shared/lib/dinero'
import { mensajeDeError } from '../../shared/lib/errores'
import { Alert } from '../../shared/ui/Alert'
import { Button } from '../../shared/ui/Button'
import { Card } from '../../shared/ui/Card'
import { ErrorState } from '../../shared/ui/ErrorState'
import { Input } from '../../shared/ui/Input'
import { PageHeader } from '../../shared/ui/PageHeader'
import { Select } from '../../shared/ui/Select'
import { Cargando, Esqueleto } from '../../shared/ui/Skeleton'
import { Cabecera, CabeceraTabla, Celda, Fila, GrupoFilas, Tabla } from '../../shared/ui/Tabla'
import { AccionFila } from '../../shared/ui/AccionFila'
import { IconoMas, IconoQuitar } from '../../shared/ui/icons'
import type { Cotizacion } from './catalogoApi'
import { DIAS, type DiaSemana } from './diasCombo'
import { PestaniasCatalogo } from './PestaniasCatalogo'
import { useCombos, useCotizar, useMargenes } from './queries'

type Linea = { clave: number; productoId: string; cantidad: string }

let siguienteClave = 1
const lineaVacia = (): Linea => ({ clave: siguienteClave++, productoId: '', cantidad: '' })

/**
 * Route /catalogo/cotizar: try prices before orders exist. Without a chosen combo the backend
 * applies the cheapest mix of active combos and unit prices (S12; by unit when nothing fits); with
 * one, the combo's price if the empanadas fit it. The automatic price only uses the combos of the
 * simulated weekday: today's business day unless another day is picked (like an order taken now).
 * Nothing is stored.
 */
export function CotizarPage() {
  const margenes = useMargenes() // active products with their tarifa and price
  const combos = useCombos()
  const cotizar = useCotizar()
  const id = useId()
  const [comboId, setComboId] = useState('')
  const [dia, setDia] = useState<DiaSemana | ''>('')
  const [lineas, setLineas] = useState<Linea[]>(() => [lineaVacia()])
  const [error, setError] = useState<string | null>(null)

  const productos = margenes.data?.productos ?? []
  const activos = combos.data?.filter((c) => c.activo) ?? []
  const combo = activos.find((c) => String(c.id) === comboId)
  const elegidas = lineas.reduce((suma, l) => suma + (Number(l.cantidad) || 0), 0)

  function cambiar(cambio: () => void) {
    cambio()
    setError(null)
    cotizar.reset() // the result on screen no longer matches what is chosen
  }

  function handleSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    const completas = lineas.filter((l) => l.productoId || l.cantidad)
    if (completas.length === 0) {
      setError('Elegí al menos una empanada.')
      return
    }
    if (completas.some((l) => !l.productoId || !Number.isInteger(Number(l.cantidad)) || Number(l.cantidad) < 1)) {
      setError('Cada ítem necesita un producto y una cantidad entera mayor a cero.')
      return
    }
    cotizar.mutate({
      comboId: combo?.id,
      dia: dia || undefined,
      lineas: completas.map((l) => ({ productoId: Number(l.productoId), cantidad: Number(l.cantidad) })),
    })
  }

  return (
    <>
      <PageHeader title="Catálogo" description="Simulá un pedido. No se guarda." />
      <PestaniasCatalogo />

      {margenes.isPending || combos.isPending ? (
        <Cargando etiqueta="Cargando productos…">
          <Esqueleto className="h-48 w-full" />
        </Cargando>
      ) : margenes.isError || combos.isError ? (
        <ErrorState
          error={margenes.error ?? combos.error}
          title="No se pudieron cargar los productos"
          onRetry={() => void Promise.all([margenes.refetch(), combos.refetch()])}
        />
      ) : (
        <div className="grid gap-4 lg:grid-cols-2 lg:items-start">
          <Card>
            <form onSubmit={handleSubmit} className="space-y-4">
              <h2 className="text-base font-semibold">Pedido de prueba</h2>
              <div className="space-y-1.5">
                <label htmlFor={`${id}-combo`} className="block text-sm font-semibold">
                  Combo
                </label>
                <Select id={`${id}-combo`} value={comboId} onChange={(e) => cambiar(() => setComboId(e.target.value))}>
                  <option value="">Automático: el precio más barato</option>
                  {activos.map((c) => (
                    <option key={c.id} value={c.id}>
                      {c.nombre} · {c.cantidad} empanadas · {formatPesos(c.precio)}
                    </option>
                  ))}
                </Select>
              </div>
              {!combo && (
                <div className="space-y-1.5">
                  <label htmlFor={`${id}-dia`} className="block text-sm font-semibold">
                    Día
                  </label>
                  <Select
                    id={`${id}-dia`}
                    value={dia}
                    onChange={(e) => cambiar(() => setDia(e.target.value as DiaSemana | ''))}
                  >
                    <option value="">Hoy</option>
                    {DIAS.map((d) => (
                      <option key={d.valor} value={d.valor}>
                        {d.nombre.charAt(0).toUpperCase() + d.nombre.slice(1)}
                      </option>
                    ))}
                  </Select>
                </div>
              )}

              <fieldset className="space-y-2">
                <legend className="text-sm font-semibold">Empanadas</legend>
                {lineas.map((linea, i) => (
                  <div key={linea.clave} className="flex items-center gap-2">
                    <Select
                      aria-label={`Producto del ítem ${i + 1}`}
                      className="min-w-0 flex-1"
                      value={linea.productoId}
                      onChange={(e) =>
                        cambiar(() =>
                          setLineas((ls) => ls.map((l) => (l.clave === linea.clave ? { ...l, productoId: e.target.value } : l))),
                        )
                      }
                    >
                      <option value="">Elegí un producto</option>
                      {productos.map((p) => (
                        <option key={p.productoId} value={p.productoId}>
                          {p.nombre} ({p.tarifaNombre})
                        </option>
                      ))}
                    </Select>
                    <Input
                      aria-label={`Cantidad del ítem ${i + 1}`}
                      className="max-w-24 shrink-0"
                      inputMode="numeric"
                      autoComplete="off"
                      placeholder="0"
                      value={linea.cantidad}
                      onChange={(e) =>
                        cambiar(() =>
                          setLineas((ls) => ls.map((l) => (l.clave === linea.clave ? { ...l, cantidad: e.target.value } : l))),
                        )
                      }
                    />
                    <AccionFila
                      peligro
                      alinear="fin"
                      pista="Quitar"
                      nombre={`Quitar el ítem ${i + 1}`}
                      icono={<IconoQuitar className="size-4.5" />}
                      disabled={lineas.length === 1}
                      onClick={() => cambiar(() => setLineas((ls) => ls.filter((l) => l.clave !== linea.clave)))}
                    />
                  </div>
                ))}
                <Button variant="ghost" className="-ml-1" onClick={() => cambiar(() => setLineas((ls) => [...ls, lineaVacia()]))}>
                  <IconoMas className="size-4.5" />
                  Agregar empanada
                </Button>
              </fieldset>

              {error && <Alert>{error}</Alert>}
              {cotizar.isError && <Alert>{mensajeDeError(cotizar.error)}</Alert>}
              <div className="flex flex-wrap items-center justify-between gap-3 border-t border-line pt-4">
                <p className="dinero text-sm text-soft">
                  {combo ? `${elegidas} de ${combo.cantidad} empanadas` : `${elegidas} empanadas`}
                </p>
                <Button type="submit" disabled={cotizar.isPending}>
                  {cotizar.isPending ? 'Calculando…' : 'Calcular'}
                </Button>
              </div>
            </form>
          </Card>

          {cotizar.data && <Resultado cotizacion={cotizar.data} />}
        </div>
      )}
    </>
  )
}

/** "Docena ×2 + Media docena": the combos charged, as the order screen says them. */
function combosAplicados(cotizacion: Cotizacion): string | null {
  const combos = cotizacion.combos ?? []
  if (combos.length === 0) return null
  return combos.map((c) => (c.veces > 1 ? `${c.nombre} ×${c.veces}` : c.nombre)).join(' + ')
}

function Resultado({ cotizacion }: { cotizacion: Cotizacion }) {
  const ahorro = cotizacion.totalSinCombo - cotizacion.total
  const automaticos = cotizacion.comboId == null ? combosAplicados(cotizacion) : null
  return (
    <section aria-label="Resultado" className="space-y-3">
      <Tabla aria-label="Detalle de la cotización">
        <CabeceraTabla>
          <Fila>
            <Cabecera lado="principal">Producto</Cabecera>
            <Cabecera>Cantidad</Cabecera>
            <Cabecera>Precio</Cabecera>
            <Cabecera>Subtotal</Cabecera>
          </Fila>
        </CabeceraTabla>
        {cotizacion.lineas.map((l) => (
          <GrupoFilas key={l.productoId}>
            <Fila>
              <Celda etiqueta="Producto" lado="principal">
                <span className="font-semibold">{l.nombre}</span> <span className="text-sm text-soft">{l.tarifaNombre}</span>
              </Celda>
              <Celda etiqueta="Cantidad" className="dinero">
                {l.cantidad}
              </Celda>
              <Celda etiqueta="Precio" className="dinero whitespace-nowrap">
                {formatPesos(l.precioUnidad)}
              </Celda>
              <Celda etiqueta="Subtotal" className="dinero whitespace-nowrap">
                {formatPesos(l.subtotal)}
              </Celda>
            </Fila>
          </GrupoFilas>
        ))}
      </Tabla>
      <Card className="space-y-1.5">
        <p className="text-sm font-medium text-soft">
          {cotizacion.comboNombre ? `Total con ${cotizacion.comboNombre}` : 'Total'}
        </p>
        <p className="dinero text-3xl font-semibold tracking-tight">{formatPesos(cotizacion.total)}</p>
        {automaticos && (
          <p className="dinero pt-1 text-base font-semibold">
            Se aplicó: {automaticos}
            {ahorro > 0 && ` · ahorra ${formatPesos(ahorro)}`}
          </p>
        )}
        {cotizacion.comboId != null && (
          <p className="dinero text-sm text-soft">
            Por unidad saldría {formatPesos(cotizacion.totalSinCombo)}
            {ahorro > 0 ? `: el combo ahorra ${formatPesos(ahorro)}.` : '.'}
          </p>
        )}
        {automaticos && <p className="dinero text-sm text-soft">Por unidad saldría {formatPesos(cotizacion.totalSinCombo)}</p>}
        {cotizacion.limiteSuperado && (
          <p className="text-sm text-soft">
            Demasiado grande para buscar combos: se calculó por unidad.
          </p>
        )}
      </Card>
    </section>
  )
}
