import { useState } from 'react'
import {
  guardarMinutosRecordatorio,
  minutosValidos,
  MINUTOS_RECORDATORIO_MAX,
  MINUTOS_RECORDATORIO_MIN,
  useMinutosRecordatorio,
} from '../pedidos/alertas/preferenciasSonido'
import { Card } from '../../shared/ui/Card'
import { Field } from '../../shared/ui/Field'
import { PageHeader } from '../../shared/ui/PageHeader'
import { PestaniasConfiguracion } from './PestaniasConfiguracion'

/**
 * Route /configuracion/pedidos, tab "Pedidos" (S3): how many minutes before `retiraA` an order still
 * Pendiente or En preparación sounds. Stored on this device only (no backend): each counter decides.
 * Saved as soon as the value is valid; out of range shows why and keeps the saved one.
 */
export function PedidosConfigPage() {
  const guardados = useMinutosRecordatorio()
  const [texto, setTexto] = useState(String(guardados))
  const valido = minutosValidos(texto.trim() === '' ? NaN : texto)
  const error = valido === null ? `Entre ${MINUTOS_RECORDATORIO_MIN} y ${MINUTOS_RECORDATORIO_MAX} minutos, enteros.` : undefined

  return (
    <>
      <PageHeader title="Configuración" />
      <PestaniasConfiguracion />
      <Card className="max-w-md">
        <Field
          label="Aviso antes del retiro (minutos)"
          type="number"
          inputMode="numeric"
          min={MINUTOS_RECORDATORIO_MIN}
          max={MINUTOS_RECORDATORIO_MAX}
          step={1}
          name="minutos-recordatorio"
          value={texto}
          onChange={(evento) => {
            setTexto(evento.target.value)
            const minutos = minutosValidos(evento.target.value)
            if (minutos !== null) guardarMinutosRecordatorio(minutos)
          }}
          onBlur={() => {
            if (valido === null) setTexto(String(guardados))
          }}
          error={error}
          hint="Suena una vez por pedido Pendiente o En preparación. Se guarda en este equipo."
        />
      </Card>
    </>
  )
}
