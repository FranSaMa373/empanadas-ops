import { useId, useState } from 'react'
import type { FormEvent } from 'react'
import { cn } from '../../../shared/lib/cn'
import { mensajeDeError } from '../../../shared/lib/errores'
import { Alert } from '../../../shared/ui/Alert'
import { Button } from '../../../shared/ui/Button'
import { Card } from '../../../shared/ui/Card'
import { Field } from '../../../shared/ui/Field'
import { claseControl } from '../../../shared/ui/controlClases'
import { IconoCheck } from '../../../shared/ui/icons'
import { useCerrarCaja, type CierreCajaVista } from './cierreApi'
import { ConfirmarCierreDialogo } from './ConfirmarCierreDialogo'
import { parseContado, textoDiferencia } from './cierreVista'

/** What the owner counted at the end of the night; the difference shows while typing. */
export function CierreForm({ vista }: { vista: CierreCajaVista }) {
  const cerrar = useCerrarCaja()
  const id = useId()
  const [mp, setMp] = useState('')
  const [efectivo, setEfectivo] = useState('')
  const [nota, setNota] = useState('')
  const [intentado, setIntentado] = useState(false)
  // Closing is final: the submit only opens the confirmation.
  const [confirmando, setConfirmando] = useState(false)

  const contadoMp = parseContado(mp)
  const contadoEfectivo = parseContado(efectivo)
  const errorMp = intentado && contadoMp == null ? 'Escribí cuánto hay en Mercado Pago (0 si no hay nada).' : undefined
  const errorEfectivo = intentado && contadoEfectivo == null ? 'Escribí cuánto efectivo contaste (0 si no hay).' : undefined

  function handleSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    setIntentado(true)
    if (contadoMp == null || contadoEfectivo == null) return
    cerrar.reset()
    setConfirmando(true)
  }

  function confirmar() {
    if (contadoMp == null || contadoEfectivo == null) return
    cerrar.mutate(
      { fecha: vista.fecha, contadoMp, contadoEfectivo, nota: nota.trim() || null },
      { onSuccess: () => setConfirmando(false) },
    )
  }

  return (
    <Card>
      <form onSubmit={handleSubmit} className="space-y-4" noValidate>
        <h2 className="text-lg font-semibold">Lo que contaste</h2>
        <div className="grid gap-4 sm:grid-cols-2">
          <div>
            <Field
              label="Contado Mercado Pago"
              inputMode="decimal"
              autoComplete="off"
              placeholder="$ 0"
              value={mp}
              error={errorMp}
              onChange={(e) => setMp(e.target.value)}
            />
            <Diferencia contado={contadoMp} esperado={vista.esperadoMp} />
          </div>
          <div>
            <Field
              label="Contado efectivo"
              inputMode="decimal"
              autoComplete="off"
              placeholder="$ 0"
              value={efectivo}
              error={errorEfectivo}
              onChange={(e) => setEfectivo(e.target.value)}
            />
            <Diferencia contado={contadoEfectivo} esperado={vista.esperadoEfectivo} />
          </div>
        </div>
        <div className="space-y-1.5">
          <label htmlFor={`${id}-nota`} className="block text-sm font-semibold">
            Nota (opcional)
          </label>
          <textarea
            id={`${id}-nota`}
            className={cn(claseControl, 'min-h-20 py-2')}
            maxLength={500}
            value={nota}
            onChange={(e) => setNota(e.target.value)}
          />
        </div>
        {cerrar.isError && !confirmando && <Alert>{mensajeDeError(cerrar.error)}</Alert>}
        <div className="flex flex-col gap-3 border-t border-line pt-4 sm:flex-row sm:items-center sm:justify-between">
          <p className="text-sm text-soft">Se cierra una sola vez: después no se pueden cobrar ni anular cobros de ese día.</p>
          <Button type="submit" className="shrink-0" disabled={cerrar.isPending}>
            <IconoCheck className="size-4.5" />
            {cerrar.isPending ? 'Cerrando…' : 'Cerrar caja'}
          </Button>
        </div>
      </form>
      {confirmando && contadoMp != null && contadoEfectivo != null && (
        <ConfirmarCierreDialogo
          vista={vista}
          contadoMp={contadoMp}
          contadoEfectivo={contadoEfectivo}
          cerrando={cerrar.isPending}
          error={cerrar.isError ? cerrar.error : null}
          onConfirmar={confirmar}
          onVolver={() => setConfirmando(false)}
        />
      )}
    </Card>
  )
}

function Diferencia({ contado, esperado }: { contado: number | null; esperado: number }) {
  if (contado == null) return null
  return <p className="dinero mt-1 text-sm font-semibold">Diferencia: {textoDiferencia(contado - esperado)}</p>
}
