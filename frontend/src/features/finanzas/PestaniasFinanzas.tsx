import { SubPestanias, type Pestania } from '../../shared/ui/SubPestanias'

const PESTANIAS: readonly Pestania[] = [
  { to: '/finanzas/cierre', etiqueta: 'Cierre de caja' },
  { to: '/finanzas/equilibrio', etiqueta: 'Equilibrio' },
]

/** "Cierre de caja | Equilibrio": the screens of Finanzas (S14, owner only). */
export function PestaniasFinanzas() {
  return <SubPestanias etiqueta="Secciones de Finanzas" pestanias={PESTANIAS} />
}
