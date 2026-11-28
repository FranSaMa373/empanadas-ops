import { useState } from 'react'
import type { FormEvent, ReactNode } from 'react'
import { useParams } from 'react-router'
import { parsePesos } from '../../shared/lib/dinero'
import { mensajeDeError } from '../../shared/lib/errores'
import { hoyIso } from '../../shared/lib/fechas'
import { useCerrarModal } from '../../shared/lib/useCerrarModal'
import { Alert } from '../../shared/ui/Alert'
import { Button } from '../../shared/ui/Button'
import { CuerpoDialog, Dialog, PieDialog } from '../../shared/ui/Dialog'
import { ErrorState } from '../../shared/ui/ErrorState'
import { Field } from '../../shared/ui/Field'
import { Cargando, Esqueleto } from '../../shared/ui/Skeleton'
import { useDialogo } from '../../shared/ui/useDialogo'
import { CampoMonto, CampoVigencia, CuerpoFormulario, ERROR_MONTO, SelectorOpciones } from './CamposCosto'
import {
  etiquetaCategoria,
  etiquetaFrecuencia,
  type Categoria,
  type CostoFijoDetalle,
  type Frecuencia,
} from './finanzasApi'
import { useActualizarCostoFijo, useCostoFijo, useCrearCostoFijo } from './queries'

const LISTA = '/configuracion/costos-fijos'

/** Route /configuracion/costos-fijos/nuevo. */
export function NuevoCostoFijoDialogo() {
  const cerrar = useCerrarModal(LISTA)
  return (
    <Dialog
      titulo="Nuevo costo fijo"
      descripcion="Un gasto que pagás vendas o no. Los sueldos van uno por persona, en Sueldos."
      onCerrar={cerrar}
    >
      <NuevoForm />
    </Dialog>
  )
}

function NuevoForm() {
  const { marcarSucio, cerrar } = useDialogo()
  const crear = useCrearCostoFijo()
  const hoy = hoyIso()
  const [concepto, setConcepto] = useState('')
  const [categoria, setCategoria] = useState<Categoria>('SERVICIOS')
  const [frecuencia, setFrecuencia] = useState<Frecuencia>('MENSUAL')
  const [montoTexto, setMontoTexto] = useState('')
  const [errorMonto, setErrorMonto] = useState<string | null>(null)
  const [desde, setDesde] = useState(hoy)
  const monto = parsePesos(montoTexto)

  async function handleSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    if (monto == null) {
      setErrorMonto(ERROR_MONTO)
      return
    }
    try {
      await crear.mutateAsync({ concepto: concepto.trim(), categoria, frecuencia, monto, vigenteDesde: desde })
      cerrar()
    } catch {
      // Rendered from crear.error below.
    }
  }

  const cambiar =
    <T,>(set: (v: T) => void) =>
    (v: T) => {
      marcarSucio()
      set(v)
    }

  return (
    <form onSubmit={handleSubmit} className="flex min-h-0 flex-1 flex-col">
      <CuerpoFormulario enviando={crear.isPending} accion="Crear costo fijo">
        <Field
          label="Concepto"
          required
          data-autofocus
          placeholder="Ej: Luz, Alquiler, Sueldo de Ana"
          value={concepto}
          onChange={(e) => cambiar(setConcepto)(e.target.value)}
        />
        <div className="grid gap-4 sm:grid-cols-2">
          <SelectorOpciones label="Categoría" value={categoria} opciones={etiquetaCategoria} onChange={cambiar(setCategoria)} />
          <SelectorOpciones label="Frecuencia" value={frecuencia} opciones={etiquetaFrecuencia} onChange={cambiar(setFrecuencia)} />
        </div>
        <CampoMonto
          label="Monto de cada pago"
          texto={montoTexto}
          centavos={monto}
          frecuencia={frecuencia}
          error={errorMonto}
          ayuda="Como te llega: si la luz viene cada dos meses, la factura bimestral entera."
          onChange={(texto) => {
            setErrorMonto(null)
            cambiar(setMontoTexto)(texto)
          }}
        />
        <CampoVigencia value={desde} max={hoy} onChange={cambiar(setDesde)} />
        {crear.isError && <Alert>{mensajeDeError(crear.error)}</Alert>}
      </CuerpoFormulario>
    </form>
  )
}

/** Route /configuracion/costos-fijos/:id/editar: concept, category and frequency. The amount has its own dialog. */
export function EditarCostoFijoDialogo() {
  const id = Number(useParams().id)
  const cerrar = useCerrarModal(LISTA)
  const costo = useCostoFijo(id)
  return (
    <Dialog
      titulo={costo.data ? `Editar ${costo.data.concepto}` : 'Editar costo fijo'}
      descripcion="El monto no se edita acá: usá “Cambiar monto”, así el anterior queda en el historial."
      onCerrar={cerrar}
    >
      <ConCosto id={id} costo={costo} onCerrar={cerrar}>
        {(c) => <EditarForm costo={c} />}
      </ConCosto>
    </Dialog>
  )
}

function EditarForm({ costo }: { costo: CostoFijoDetalle }) {
  const { marcarSucio, estaSucio, cerrar } = useDialogo()
  const actualizar = useActualizarCostoFijo(costo.id)
  const [concepto, setConcepto] = useState(costo.concepto)
  const [categoria, setCategoria] = useState<Categoria>(costo.categoria)
  const [frecuencia, setFrecuencia] = useState<Frecuencia>(costo.frecuencia)

  async function handleSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    if (!estaSucio()) {
      cerrar()
      return
    }
    try {
      await actualizar.mutateAsync({ concepto: concepto.trim(), categoria, frecuencia, version: costo.version })
      cerrar()
    } catch {
      // Rendered from actualizar.error below.
    }
  }

  return (
    <form onSubmit={handleSubmit} className="flex min-h-0 flex-1 flex-col">
      <CuerpoFormulario enviando={actualizar.isPending} accion="Guardar cambios">
        <Field
          label="Concepto"
          required
          data-autofocus
          value={concepto}
          onChange={(e) => {
            marcarSucio()
            setConcepto(e.target.value)
          }}
        />
        <SelectorOpciones
          label="Categoría"
          value={categoria}
          opciones={etiquetaCategoria}
          onChange={(v) => {
            marcarSucio()
            setCategoria(v)
          }}
        />
        <SelectorOpciones
          label="Frecuencia"
          value={frecuencia}
          opciones={etiquetaFrecuencia}
          hint="Cambiarla cambia cómo se lee el monto actual (por pago) y los totales por semana y mes."
          onChange={(v) => {
            marcarSucio()
            setFrecuencia(v)
          }}
        />
        {actualizar.isError && <Alert>{mensajeDeError(actualizar.error)}</Alert>}
      </CuerpoFormulario>
    </form>
  )
}

type ConCostoProps = {
  id: number
  costo: ReturnType<typeof useCostoFijo>
  onCerrar: () => void
  children: (costo: CostoFijoDetalle) => ReactNode
}

/** A dialog body that needs the cost: skeleton, then error with retry, then the content. */
export function ConCosto({ id, costo, onCerrar, children }: ConCostoProps) {
  if (costo.isError || !Number.isInteger(id)) {
    return (
      <>
        <CuerpoDialog>
          <ErrorState
            error={costo.error ?? new Error('No existe ese costo fijo')}
            title="No se pudo cargar el costo fijo"
            onRetry={() => void costo.refetch()}
          />
        </CuerpoDialog>
        <PieDialog>
          <span />
          <Button variant="secondary" onClick={onCerrar}>
            Cerrar
          </Button>
        </PieDialog>
      </>
    )
  }
  if (!costo.data) {
    return (
      <CuerpoDialog>
        <Cargando etiqueta="Cargando…">
          <Esqueleto className="h-32 w-full" />
        </Cargando>
      </CuerpoDialog>
    )
  }
  return <>{children(costo.data)}</>
}
