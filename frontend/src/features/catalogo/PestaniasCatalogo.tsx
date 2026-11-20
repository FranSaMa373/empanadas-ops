import { SubPestanias, type Pestania } from '../../shared/ui/SubPestanias'

const PESTANIAS: readonly Pestania[] = [
  // The margins tab owns its dialog (/catalogo/productos/:id/tarifa).
  {
    to: '/catalogo',
    etiqueta: 'Márgenes',
    activa: (p) => !['/catalogo/tarifas', '/catalogo/combos', '/catalogo/cotizar'].some((t) => p.startsWith(t)),
  },
  { to: '/catalogo/tarifas', etiqueta: 'Tarifas', activa: (p) => p.startsWith('/catalogo/tarifas') },
  { to: '/catalogo/combos', etiqueta: 'Combos', activa: (p) => p.startsWith('/catalogo/combos') },
  { to: '/catalogo/cotizar', etiqueta: 'Cotizar' },
]

/** "Márgenes | Tarifas | Combos | Cotizar": the screens of the Catálogo section. */
export function PestaniasCatalogo() {
  return <SubPestanias etiqueta="Secciones del Catálogo" pestanias={PESTANIAS} />
}
