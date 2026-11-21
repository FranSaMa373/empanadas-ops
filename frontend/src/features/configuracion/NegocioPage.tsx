import { DiasAbiertosForm } from '../finanzas/DiasAbiertosForm'
import { HorarioJornadaForm } from '../pedidos/HorarioJornadaForm'
import { PageHeader } from '../../shared/ui/PageHeader'
import { PestaniasConfiguracion } from './PestaniasConfiguracion'

/**
 * Route /configuracion, tab "Negocio" (S9): the basic settings of the shop in one place. Each
 * setting belongs to its module (finanzas, pedidos) and keeps its own form and save button;
 * Configuración only gathers them.
 */
export function NegocioPage() {
  return (
    <>
      <PageHeader
        title="Configuración"
        description="Lo básico del negocio: cuándo abre y lo que pagás vendas o no."
      />
      <PestaniasConfiguracion />
      <div className="grid gap-4 lg:grid-cols-2">
        <DiasAbiertosForm />
        <HorarioJornadaForm />
      </div>
    </>
  )
}
