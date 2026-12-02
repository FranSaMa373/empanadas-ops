import { SubPestanias, type Pestania } from '../../shared/ui/SubPestanias'

const PESTANIAS: readonly Pestania[] = [
  { to: '/configuracion', etiqueta: 'Negocio' },
  { to: '/configuracion/pedidos', etiqueta: 'Pedidos' },
  // The list tab owns its dialogs (/configuracion/costos-fijos/nuevo, /configuracion/costos-fijos/:id…).
  { to: '/configuracion/costos-fijos', etiqueta: 'Costos fijos', activa: (p) => p.startsWith('/configuracion/costos-fijos') },
  // S5: who can log in; its dialogs live under it too.
  { to: '/configuracion/usuarios', etiqueta: 'Usuarios', activa: (p) => p.startsWith('/configuracion/usuarios') },
]

/** "Negocio | Pedidos | Costos fijos | Usuarios": the screens of Configuración (S9, owner only). */
export function PestaniasConfiguracion() {
  return <SubPestanias etiqueta="Secciones de Configuración" pestanias={PESTANIAS} />
}
