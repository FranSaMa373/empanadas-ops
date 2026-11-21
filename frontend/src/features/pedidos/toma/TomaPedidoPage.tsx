import { useQueryClient } from '@tanstack/react-query'
import { useEffect, useMemo, useRef, useState } from 'react'
import { mensajeDeError } from '../../../shared/lib/errores'
import { cn } from '../../../shared/lib/cn'
import { Alert } from '../../../shared/ui/Alert'
import { ErrorState } from '../../../shared/ui/ErrorState'
import { Cargando, Esqueleto } from '../../../shared/ui/Skeleton'
import { dejarALaCola, imprimirComanda, mientrasSeCrea, type ResultadoImpresion } from '../impresion/impresora'
import { AvisosRechazo } from '../impresion/AvisosRechazo'
import { useColaImpresion } from '../impresion/useColaImpresion'
import { getComanda, type ProductoToma } from '../pedidosApi'
import { clavesPedidos, useCotizacionPedido, useCrearPedido, useDatosToma } from '../queries'
import { CabeceraToma } from './CabeceraToma'
import { GrillaGustos } from './GrillaGustos'
import { HoraRetiro } from './HoraRetiro'
import { PieToma } from './PieToma'
import {
  faltaParaImprimir,
  lineasDe,
  MOSTRADOR,
  pedidasDe,
  sumar,
  totales,
  type Cantidades,
  type Columna,
  type Retiro,
} from './tomaPedido'
import { useDemorado } from './useDemorado'

type Aviso = { texto: string; tono: 'normal' | 'falta' | 'ok' }

const AYUDA = 'Anotá cada gusto en su columna: Horno o Frita. Si piden de las dos, van en la misma fila.'

function avisoDeImpresion(r: ResultadoImpresion, deLaCola: boolean): Aviso {
  const p = r.pedido
  const quien = p.nombre ? ` de ${p.nombre}` : ''
  const base = `Pedido N° ${p.numero}${quien} impreso${deLaCola ? ' (desde la cola)' : ''} (local y cocina).`
  // The explanation goes in the notice of <AvisosRechazo />.
  if (r.rechazo) return { tono: 'falta', texto: base }
  if (r.sinConfirmar) return { tono: 'falta', texto: `${base} No se pudo avisar al sistema: se reintenta solo.` }
  if (p.avisosStock.length) return { tono: 'falta', texto: `${base} Stock: ${p.avisosStock.join(' ')}` }
  return { tono: 'ok', texto: base }
}

/** Toma de pedido (S1): the paper comanda on screen, artboard 05. Staff and owner. */
export function TomaPedidoPage() {
  const toma = useDatosToma()
  const crear = useCrearPedido()
  const [cantidades, setCantidades] = useState<Cantidades>({})
  const [retiro, setRetiro] = useState<Retiro>(null)
  const [sinCombo, setSinCombo] = useState(false)
  const [nombre, setNombre] = useState('')
  const [telefono, setTelefono] = useState('')
  const [aviso, setAviso] = useState<Aviso | null>(null)
  const [error, setError] = useState<string | null>(null)
  const [imprimiendo, setImprimiendo] = useState(false)
  const nombreRef = useRef<HTMLInputElement>(null)
  const queryClient = useQueryClient()
  // Printing took stock and moved the order: the rows' stock and tonight's list ask again.
  const refrescar = () =>
    Promise.all(
      [clavesPedidos.todos, ['stock'], ['productos']].map((queryKey) => queryClient.invalidateQueries({ queryKey })),
    )

  // Orders that reach the queue some other way print here too (S6).
  const { rechazos, descartarRechazos } = useColaImpresion((r) => setAviso(avisoDeImpresion(r, true)))

  const productos = useMemo(() => toma.data?.productos ?? [], [toma.data])
  const horarios = useMemo(() => toma.data?.horarios ?? [], [toma.data])
  // A chosen slot that has already passed (the screen stayed open) is no longer valid.
  const retiroValido: Retiro = retiro === null || retiro === MOSTRADOR || horarios.includes(retiro) ? retiro : null
  const { horno, fritas, total: cantidad } = totales(cantidades)
  const lineas = useMemo(() => lineasDe(cantidades, productos), [cantidades, productos])
  const pedidoACotizar = useDemorado(lineas.length ? { lineas, usarCombos: true } : null, 250)
  const cotizacion = useCotizacionPedido(lineas.length ? pedidoACotizar : null)
  const falta = faltaParaImprimir(cantidad, retiroValido)
  // Inside the app frame (top bar) there is less height than on artboard 05: tighten from 6 rows per column.
  const denso = Math.ceil(productos.length / 2) >= 6

  function onSumar(p: ProductoToma, columna: Columna, delta: number) {
    const nuevas = sumar(cantidades, p.id, columna, delta)
    setCantidades(nuevas)
    setError(null)
    const c = nuevas[p.id] ?? { h: 0, f: 0 }
    const pedidas = pedidasDe(nuevas, p.id)
    const hecho = `${p.nombre}: ${c.h} al horno, ${c.f} frita${c.f === 1 ? '' : 's'}.`
    // S3: the manual screen may go over the stock; it warns, it does not block.
    if (delta > 0 && pedidas > p.stock) {
      setAviso({ tono: 'falta', texto: `${hecho} Anotaste ${pedidas} y hoy hay ${p.stock}: se puede igual, se hacen en el momento.` })
    } else {
      setAviso({ tono: 'normal', texto: hecho })
    }
  }

  async function imprimir() {
    if (falta || imprimiendo) return
    setImprimiendo(true)
    setError(null)
    let creado: { id: number; numero: number } | null = null
    try {
      const pedido = await mientrasSeCrea(() =>
        crear.mutateAsync({
          lineas,
          retiraA: retiroValido === MOSTRADOR ? undefined : (retiroValido ?? undefined),
          nombre: nombre.trim() || undefined,
          telefono: telefono.trim() || undefined,
          usarCombos: !sinCombo,
        }),
      )
      creado = pedido
      // Saved: the screen is ready for the next order while the comanda prints.
      setCantidades({})
      setRetiro(null)
      setSinCombo(false)
      setNombre('')
      setTelefono('')
      nombreRef.current?.focus()
      const comanda = await getComanda(pedido.id)
      setAviso(avisoDeImpresion(await imprimirComanda(comanda), false))
      void refrescar()
    } catch (e) {
      if (creado) {
        dejarALaCola(creado.id)
        setAviso({ tono: 'falta', texto: `Se guardó el pedido N° ${creado.numero}; la comanda sale en unos segundos.` })
      } else {
        setError(mensajeDeError(e, 'No se pudo guardar el pedido. Volvé a intentarlo.'))
      }
    } finally {
      setImprimiendo(false)
    }
  }

  // Ctrl+P prints this comanda instead of the page (as on the artboard).
  const imprimirRef = useRef(imprimir)
  useEffect(() => {
    imprimirRef.current = imprimir
  })
  useEffect(() => {
    function onKeyDown(e: KeyboardEvent) {
      if ((e.ctrlKey || e.metaKey) && e.key.toLowerCase() === 'p') {
        e.preventDefault()
        void imprimirRef.current()
      }
    }
    window.addEventListener('keydown', onKeyDown)
    return () => window.removeEventListener('keydown', onKeyDown)
  }, [])

  if (toma.isPending) {
    return (
      <Cargando etiqueta="Cargando la comanda…">
        <div className="space-y-3">
          <Esqueleto className="h-20 w-full" />
          <Esqueleto className="h-16 w-full" />
          <Esqueleto className="h-96 w-full" />
        </div>
      </Cargando>
    )
  }
  if (toma.isError) {
    return <ErrorState error={toma.error} title="No se pudo cargar la comanda" onRetry={() => void toma.refetch()} />
  }

  const textoAviso = aviso ?? { tono: 'normal' as const, texto: cantidad ? '' : AYUDA }
  return (
    <section
      aria-labelledby="h-toma"
      className={cn(
        'flex flex-col rounded-panel border border-line-strong bg-panel px-4 py-2.5 text-[18px] leading-[1.35] lg:min-h-[calc(100dvh-4rem)]',
        denso ? 'gap-1' : 'gap-2',
      )}
    >
      <h1 id="h-toma" className="sr-only">
        Comanda nueva
      </h1>
      <CabeceraToma
        numero={toma.data.proximoNumero}
        retiro={retiroValido}
        horno={horno}
        fritas={fritas}
        nombre={nombre}
        telefono={telefono}
        denso={denso}
        nombreRef={nombreRef}
        onNombre={setNombre}
        onTelefono={setTelefono}
      />
      <HoraRetiro ahora={toma.data.ahora} horarios={horarios} retiro={retiroValido} denso={denso} onRetiro={setRetiro} />
      {productos.length === 0 ? (
        <p className="py-10 text-center text-soft">
          No hay productos activos para la comanda. El dueño los carga en Productos.
        </p>
      ) : (
        <GrillaGustos productos={productos} cantidades={cantidades} denso={denso} onSumar={onSumar} />
      )}
      <AvisosRechazo rechazos={rechazos} onDescartar={descartarRechazos} />
      {error ? (
        <Alert>{error}</Alert>
      ) : (
        <p
          role="status"
          className={cn(
            denso ? 'min-h-6 text-[15px] font-semibold' : 'min-h-7.5 text-[16px] font-semibold',
            textoAviso.tono === 'falta' && 'text-accent',
            textoAviso.tono === 'ok' && 'self-start rounded-control bg-ok-wash px-2.5 py-1 text-ok',
          )}
        >
          {textoAviso.texto}
        </p>
      )}
      <PieToma
        cantidad={cantidad}
        horno={horno}
        fritas={fritas}
        cotizacion={cantidad ? cotizacion.data : undefined}
        cotizacionFallo={cotizacion.isError}
        sinCombo={sinCombo}
        onSinCombo={setSinCombo}
        falta={falta}
        imprimiendo={imprimiendo}
        denso={denso}
        onImprimir={() => void imprimir()}
      />
    </section>
  )
}
