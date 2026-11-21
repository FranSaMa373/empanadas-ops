import { useQueryClient } from '@tanstack/react-query'
import { useEffect, useMemo, useRef, useState } from 'react'
import { mensajeDeError } from '../../../shared/lib/errores'
import { cn } from '../../../shared/lib/cn'
import { Alert } from '../../../shared/ui/Alert'
import { ErrorState } from '../../../shared/ui/ErrorState'
import { Cargando, Esqueleto } from '../../../shared/ui/Skeleton'
import { useDialogo } from '../../../shared/ui/useDialogo'
import { dejarALaCola, imprimirComanda, mientrasSeCrea, type ResultadoImpresion } from '../impresion/impresora'
import { AvisosRechazo } from '../impresion/AvisosRechazo'
import { useColaImpresion } from '../impresion/useColaImpresion'
import { getComanda, type ProductoToma } from '../pedidosApi'
import { clavesPedidos, useCotizacionPedido, useCrearPedido, useDatosToma } from '../queries'
import { BotonCerrar, CabeceraToma, type Paso } from './CabeceraToma'
import { GrillaGustos } from './GrillaGustos'
import { HoraRetiro } from './HoraRetiro'
import { ClienteToma, PieRetiro, ResumenToma } from './PasoRetiro'
import { PieToma } from './PieToma'
import {
  faltaParaImprimir,
  faltaParaSeguir,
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

/**
 * Toma de pedido (S1, S10, L14): the paper comanda on screen inside the large "Tomar pedido" dialog
 * over the Pedidos list, in two steps so there is less on screen at once — 1 "Gustos" (the grid,
 * the count and the live total with the combo), 2 "Retiro y cliente" (the pickup time, name, phone,
 * a summary and "Imprimir comanda"). Staff and owner. After printing it goes back to step 1, empty
 * for the next order; closing with something written asks first.
 */
export function TomaPedido() {
  const dialogo = useDialogo()
  const toma = useDatosToma()
  const crear = useCrearPedido()
  const [paso, setPaso] = useState<Paso>(1)
  const [cantidades, setCantidades] = useState<Cantidades>({})
  const [retiro, setRetiro] = useState<Retiro>(null)
  const [sinCombo, setSinCombo] = useState(false)
  const [nombre, setNombre] = useState('')
  const [telefono, setTelefono] = useState('')
  const [aviso, setAviso] = useState<Aviso | null>(null)
  const [error, setError] = useState<string | null>(null)
  const [imprimiendo, setImprimiendo] = useState(false)
  const nombreRef = useRef<HTMLInputElement>(null)
  const tituloRef = useRef<HTMLHeadingElement>(null)
  const pasoInicial = useRef(paso)
  const queryClient = useQueryClient()
  // Printing took stock and moved the order: the rows' stock and tonight's list ask again.
  const refrescar = () =>
    Promise.all(
      [clavesPedidos.todos, ['stock'], ['productos']].map((queryKey) => queryClient.invalidateQueries({ queryKey })),
    )

  // The queue itself runs on the Pedidos page underneath (S6); here only its notices of comandas
  // printed for an order that was no longer printable.
  const { rechazos, descartarRechazos } = useColaImpresion(undefined, false)

  const productos = useMemo(() => toma.data?.productos ?? [], [toma.data])
  const horarios = useMemo(() => toma.data?.horarios ?? [], [toma.data])
  // A chosen slot that has already passed (the screen stayed open) is no longer valid.
  const retiroValido: Retiro = retiro === null || retiro === MOSTRADOR || horarios.includes(retiro) ? retiro : null
  const { horno, fritas, total: cantidad } = totales(cantidades)
  const lineas = useMemo(() => lineasDe(cantidades, productos), [cantidades, productos])
  const pedidoACotizar = useDemorado(lineas.length ? { lineas, usarCombos: true } : null, 250)
  const cotizacion = useCotizacionPedido(lineas.length ? pedidoACotizar : null)
  const falta = faltaParaImprimir(cantidad, retiroValido)
  const faltaSeguir = faltaParaSeguir(cantidad)
  // A new step: focus goes to its heading ("Paso 2 de 2 · Retiro y cliente"), not on first render.
  useEffect(() => {
    if (paso === pasoInicial.current) return
    pasoInicial.current = paso
    tituloRef.current?.focus()
  }, [paso])
  // As on artboard 05: more than 6 rows per column (16 products) tightens the rows.
  const denso = Math.ceil(productos.length / 2) > 6
  // Unsaved = anything written for this order: closing asks before discarding it.
  const sucio = cantidad > 0 || nombre.trim() !== '' || telefono.trim() !== ''
  useEffect(() => {
    if (sucio) dialogo.marcarSucio()
    else dialogo.marcarLimpio()
  }, [sucio, dialogo])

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
    if (paso !== 2 || falta || imprimiendo) return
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
      setPaso(1)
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

  // Ctrl+P prints this comanda instead of the page (as on the artboard), only from step 2 and when it
  // can print; on step 1 it does nothing (never the browser's print of the page) while the dialog is open.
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
      <div className="p-4">
        <Cargando etiqueta="Cargando la comanda…">
          <div className="space-y-3">
            <Esqueleto className="h-20 w-full" />
            <Esqueleto className="h-16 w-full" />
            <Esqueleto className="h-96 w-full" />
          </div>
        </Cargando>
      </div>
    )
  }
  if (toma.isError) {
    return (
      <div className="space-y-3 p-4">
        <ErrorState error={toma.error} title="No se pudo cargar la comanda" onRetry={() => void toma.refetch()} />
        <BotonCerrar onCerrar={dialogo.solicitarCierre} />
      </div>
    )
  }

  const textoAviso = aviso ?? { tono: 'normal' as const, texto: cantidad || paso === 2 ? '' : AYUDA }
  const estado = error ? (
    <Alert>{error}</Alert>
  ) : (
    <p
      role="status"
      className={cn(
        denso && paso === 1 ? 'min-h-6 text-[15px] font-semibold' : 'min-h-7.5 text-[16px] font-semibold',
        textoAviso.tono === 'falta' && 'text-accent',
        textoAviso.tono === 'ok' && 'self-start rounded-control bg-ok-wash px-2.5 py-1 text-ok',
      )}
    >
      {textoAviso.texto}
    </p>
  )
  return (
    <section
      aria-label="Comanda nueva"
      data-paso={paso}
      className={cn(
        // Only the flavour grid shrinks and scrolls (S11); the rest keeps its height. The section
        // scrolls as a whole only when even the grid's minimum does not fit (a very short window).
        'flex min-h-0 flex-1 flex-col overflow-y-auto px-4 py-2.5 text-[18px] leading-[1.35] *:flex-none *:data-grilla-gustos:flex-auto',
        paso === 2 ? 'gap-4' : denso ? 'gap-1' : 'gap-2',
      )}
    >
      <CabeceraToma
        paso={paso}
        numero={toma.data.proximoNumero}
        retiro={retiroValido}
        horno={horno}
        fritas={fritas}
        denso={denso}
        tituloRef={tituloRef}
        cerrar={<BotonCerrar onCerrar={dialogo.solicitarCierre} />}
      />
      {paso === 1 ? (
        <>
          {productos.length === 0 ? (
            <p className="py-10 text-center text-soft">
              No hay productos activos para la comanda. El dueño los carga en Productos.
            </p>
          ) : (
            <GrillaGustos productos={productos} cantidades={cantidades} denso={denso} onSumar={onSumar} />
          )}
          <AvisosRechazo rechazos={rechazos} onDescartar={descartarRechazos} />
          {estado}
          <PieToma
            cantidad={cantidad}
            horno={horno}
            fritas={fritas}
            cotizacion={cantidad ? cotizacion.data : undefined}
            cotizacionFallo={cotizacion.isError}
            sinCombo={sinCombo}
            onSinCombo={setSinCombo}
            falta={faltaSeguir}
            denso={denso}
            onSiguiente={() => {
              setAviso(null)
              setPaso(2)
            }}
          />
        </>
      ) : (
        <>
          <HoraRetiro ahora={toma.data.ahora} horarios={horarios} retiro={retiroValido} denso={false} onRetiro={setRetiro} />
          <ClienteToma
            nombre={nombre}
            telefono={telefono}
            nombreRef={nombreRef}
            onNombre={setNombre}
            onTelefono={setTelefono}
          />
          <ResumenToma
            horno={horno}
            fritas={fritas}
            cotizacion={cantidad ? cotizacion.data : undefined}
            cotizacionFallo={cotizacion.isError}
            sinCombo={sinCombo}
          />
          <AvisosRechazo rechazos={rechazos} onDescartar={descartarRechazos} />
          {estado}
          <PieRetiro
            falta={falta}
            imprimiendo={imprimiendo}
            onVolver={() => {
              setError(null)
              setPaso(1)
            }}
            onImprimir={() => void imprimir()}
          />
        </>
      )}
    </section>
  )
}
