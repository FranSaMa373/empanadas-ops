import { Outlet } from 'react-router'
import type { Me } from '../api/client'
import { EmptyState } from '../shared/ui/EmptyState'

type Props = {
  usuario: Me
}

/**
 * Hides owner-only screens from employees. This is UX, not security:
 * the backend answers 403 anyway (SecurityConfig).
 */
export function SoloDuenio({ usuario }: Props) {
  if (usuario.rol !== 'DUENIO') {
    return <EmptyState title="No tenés permiso para ver esta sección." />
  }
  return <Outlet />
}
