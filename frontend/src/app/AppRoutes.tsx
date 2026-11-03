import { Navigate, Route, Routes } from 'react-router'
import type { Me } from '../api/client'
import { ComprasPage } from '../features/abastecimiento/ComprasPage'
import { EditarCompraPage } from '../features/abastecimiento/EditarCompraPage'
import { InsumosPage } from '../features/abastecimiento/InsumosPage'
import { NuevaCompraPage } from '../features/abastecimiento/NuevaCompraPage'
import { HomePage } from '../features/inicio/HomePage'
import { AppLayout } from './AppLayout'
import { SoloDuenio } from './SoloDuenio'

type Props = {
  usuario: Me
  onLogout: () => Promise<void>
}

/** Only reached with a valid session: App renders LoginPage before this. */
export function AppRoutes({ usuario, onLogout }: Props) {
  return (
    <Routes>
      <Route element={<AppLayout usuario={usuario} onLogout={onLogout} />}>
        <Route index element={<HomePage usuario={usuario} />} />

        <Route element={<SoloDuenio usuario={usuario} />}>
          <Route path="insumos" element={<InsumosPage />} />
          <Route path="compras" element={<ComprasPage />} />
          <Route path="compras/nueva" element={<NuevaCompraPage />} />
          <Route path="compras/:id/editar" element={<EditarCompraPage />} />
        </Route>

        <Route path="*" element={<Navigate to="/" replace />} />
      </Route>
    </Routes>
  )
}
