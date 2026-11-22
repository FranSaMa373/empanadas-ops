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
      <PageHeader
        title="Configuración"
        description="Lo básico del negocio: cuándo abre y lo que pagás vendas o no."
      />
      <PestaniasConfiguracion />
      <div className="max-w-4xl">
        <HorarioJornadaForm />
      </div>
    </>
  )
}
