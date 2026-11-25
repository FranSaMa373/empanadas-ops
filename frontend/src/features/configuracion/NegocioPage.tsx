import { HorarioJornadaForm } from '../pedidos/HorarioJornadaForm'
import { PageHeader } from '../../shared/ui/PageHeader'
import { PestaniasConfiguracion } from './PestaniasConfiguracion'

/**
 * Route /configuracion, tab "Negocio" (S9, S15): the shop's week of opening hours. "Días que abre"
 * is no longer a setting: it is derived from the days with hours (Equilibrio reads it).
 */
export function NegocioPage() {
  return (
    <>
      <PageHeader title="Configuración" />
      <PestaniasConfiguracion />
      <div className="max-w-5xl">
        <HorarioJornadaForm />
      </div>
    </>
  )
}
