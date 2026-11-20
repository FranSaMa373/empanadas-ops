import { SubPestanias, type Pestania } from '../../shared/ui/SubPestanias'

const PESTANIAS: readonly Pestania[] = [
  // The list tab owns its dialogs (/costos-fijos/nuevo, /costos-fijos/:id…).
  { to: '/costos-fijos', etiqueta: 'Costos fijos', activa: (p) => !p.startsWith('/costos-fijos/equilibrio') },
  { to: '/costos-fijos/equilibrio', etiqueta: 'Equilibrio' },
]

/** "Costos fijos | Equilibrio": the screens of the Costos fijos section. */
export function PestaniasCostosFijos() {
  return <SubPestanias etiqueta="Secciones de Costos fijos" pestanias={PESTANIAS} />
}
