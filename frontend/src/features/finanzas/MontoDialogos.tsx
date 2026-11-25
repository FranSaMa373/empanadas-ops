import { useState } from 'react'
import type { FormEvent } from 'react'
import { useLocation, useParams } from 'react-router'
import { formatPesos, parsePesos } from '../../shared/lib/dinero'
import { mensajeDeError } from '../../shared/lib/errores'
import { formatFecha, hoyIso } from '../../shared/lib/fechas'
import { estadoModal, useCerrarModal } from '../../shared/lib/useCerrarModal'
import { Alert } from '../../shared/ui/Alert'
import { Button, ButtonLink } from '../../shared/ui/Button'
import { AccionesDialog, CuerpoDialog, Dato, Datos, Dialog, PieDialog, TituloSeccion } from '../../shared/ui/Dialog'
import { Insignia } from '../../shared/ui/Insignia'
import { useDialogo } from '../../shared/ui/useDialogo'
import { IconoMoneda } from '../../shared/ui/icons'
import { CampoMonto, CampoVigencia, CuerpoFormulario, ERROR_MONTO } from './CamposCosto'
import { ConCosto } from './CostoFijoDialogos'
import { etiquetaCategoria, etiquetaFrecuencia, type CostoFijoDetalle } from './finanzasApi'
import { useAgregarMonto, useCostoFijo } from './queries'

const LISTA = '/configuracion/costos-fijos'

/** Route /configuracion/costos-fijos/:id/monto: a new amount from a date; the previous one stays in the history. */
export function CambiarMontoDialogo() {
  const id = Number(useParams().id)
  const cerrar = useCerrarModal(LISTA)
  const costo = useCostoFijo(id)
  return (
    <Dialog titulo={costo.data ? `Cambiar monto de ${costo.data.concepto}` : 'Cambiar monto'} onCerrar={cerrar}>
      <ConCosto id={id} costo={costo} onCerrar={cerrar}>
        {(c) => <CambiarMontoForm costo={c} />}
      </ConCosto>
    </Dialog>
  )
}

function CambiarMontoForm({ costo }: { costo: CostoFijoDetalle }) {
  const { marcarSucio, cerrar } = useDialogo()
  const agregar = useAgregarMonto(costo.id)
  const hoy = hoyIso()
  const [montoTexto, setMontoTexto] = useState('')
  const [errorMonto, setErrorMonto] = useState<string | null>(null)
  const [desde, setDesde] = useState(hoy)
  const monto = parsePesos(montoTexto)
  const frecuencia = etiquetaFrecuencia[costo.frecuencia].toLowerCase()

  async function handleSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    if (monto == null) {
      setErrorMonto(ERROR_MONTO)
      return
    }
    try {
      await agregar.mutateAsync({ monto, vigenteDesde: desde })
      cerrar()
    } catch {
      // Rendered from agregar.error below.
    }
  }

  return (
    <form onSubmit={handleSubmit} className="flex min-h-0 flex-1 flex-col">
      <CuerpoFormulario enviando={agregar.isPending} accion="Guardar">
        <p className="text-sm text-soft">
          Ahora <span className="dinero font-semibold text-ink">{formatPesos(costo.montoActual)}</span> {frecuencia}, desde{' '}
          <span className="dinero">{formatFecha(costo.vigenteDesde)}</span>
        </p>
        <CampoMonto
          label={`Nuevo monto (${frecuencia})`}
          texto={montoTexto}
          centavos={monto}
          frecuencia={costo.frecuencia}
          error={errorMonto}
          ayuda=""
          autofocus
          onChange={(texto) => {
            marcarSucio()
            setErrorMonto(null)
            setMontoTexto(texto)
          }}
        />
        <CampoVigencia
          value={desde}
          max={hoy}
          hint="Si es anterior a la del actual, no lo reemplaza."
          onChange={(v) => {
            marcarSucio()
            setDesde(v)
          }}
        />
        {agregar.isError && <Alert>{mensajeDeError(agregar.error)}</Alert>}
      </CuerpoFormulario>
    </form>
  )
}

/** Route /configuracion/costos-fijos/:id: the cost and every amount it had, newest first. */
export function CostoFijoDetalleDialogo() {
  const id = Number(useParams().id)
  const cerrar = useCerrarModal(LISTA)
  const costo = useCostoFijo(id)
  return (
    <Dialog titulo={costo.data?.concepto ?? 'Costo fijo'} onCerrar={cerrar}>
      <ConCosto id={id} costo={costo} onCerrar={cerrar}>
        {(c) => <Detalle costo={c} onCerrar={cerrar} />}
      </ConCosto>
    </Dialog>
  )
}

function Detalle({ costo, onCerrar }: { costo: CostoFijoDetalle; onCerrar: () => void }) {
  const { search } = useLocation()
  // The current amount is the one the backend reports (the latest dated up to today), not merely the first row.
  const actual = costo.historial.find((m) => m.vigenteDesde === costo.vigenteDesde && m.monto === costo.montoActual)

  return (
    <>
      <CuerpoDialog className="space-y-4">
        <Datos>
          <Dato etiqueta="Categoría">{etiquetaCategoria[costo.categoria]}</Dato>
          <Dato etiqueta="Frecuencia">{etiquetaFrecuencia[costo.frecuencia]}</Dato>
          <Dato etiqueta="Por semana">
            <span className="dinero">{formatPesos(costo.semanal)}</span>
          </Dato>
          <Dato etiqueta="Por mes">
            <span className="dinero font-semibold">{formatPesos(costo.mensual)}</span>
          </Dato>
          <Dato etiqueta="Estado">
            {costo.activo ? <Insignia tono="ok">Activo</Insignia> : <Insignia tono="apagada">Inactivo</Insignia>}
          </Dato>
        </Datos>
        <section aria-labelledby="titulo-montos">
          <TituloSeccion id="titulo-montos">Montos</TituloSeccion>
          <ol className="divide-y divide-line border-y border-line" aria-label="Montos, el más nuevo primero">
            {costo.historial.map((m) => (
              <li key={m.id} className="flex items-center justify-between gap-3 py-2">
                <span className="dinero text-soft">desde {formatFecha(m.vigenteDesde)}</span>
                <span className="flex items-center gap-2">
                  {m === actual && <Insignia tono="ok">Actual</Insignia>}
                  <span className="dinero font-semibold whitespace-nowrap">{formatPesos(m.monto)}</span>
                </span>
              </li>
            ))}
          </ol>
        </section>
      </CuerpoDialog>
      <PieDialog>
        <span />
        <AccionesDialog>
          <Button variant="secondary" onClick={onCerrar} data-autofocus>
            Cerrar
          </Button>
          {costo.activo && (
            // Pushed (not replaced): closing the amount dialog comes back to this history.
            <ButtonLink to={{ pathname: `/configuracion/costos-fijos/${costo.id}/monto`, search }} state={estadoModal}>
              <IconoMoneda className="size-4.5" />
              Cambiar monto
            </ButtonLink>
          )}
        </AccionesDialog>
      </PieDialog>
    </>
  )
}
