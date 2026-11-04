import { Navigate, Route, Routes } from 'react-router'
import type { Me } from '../api/client'
import { ComprasPage } from '../features/abastecimiento/ComprasPage'
import { DetalleCompraDialogo, EditarCompraDialogo, NuevaCompraDialogo } from '../features/abastecimiento/CompraDialogos'
import { InsumosPage } from '../features/abastecimiento/InsumosPage'
import { EditarInsumoDialogo, NuevoInsumoDialogo } from '../features/abastecimiento/InsumoDialogo'
import { HomePage } from '../features/inicio/HomePage'
import { EditarProductoDialogo, NuevoProductoDialogo } from '../features/productos/ProductoDialogos'
import { ProductoPage } from '../features/productos/ProductoPage'
import { ProductosPage } from '../features/productos/ProductosPage'
import { RecetaDialogo } from '../features/productos/RecetaDialogo'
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
          {/* Create/detail/edit are dialogs: these routes render the list with the dialog open on top. */}
          <Route path="insumos" element={<InsumosPage />}>
            <Route path="nuevo" element={<NuevoInsumoDialogo />} />
            <Route path=":id/editar" element={<EditarInsumoDialogo />} />
          </Route>
          <Route path="compras" element={<ComprasPage />}>
            <Route path="nueva" element={<NuevaCompraDialogo />} />
            <Route path=":id" element={<DetalleCompraDialogo />} />
            <Route path=":id/editar" element={<EditarCompraDialogo />} />
          </Route>
          <Route path="productos" element={<ProductosPage />}>
            <Route path="nuevo" element={<NuevoProductoDialogo />} />
            <Route path=":id/editar" element={<EditarProductoDialogo />} />
          </Route>
          {/* The product is a page of its own (recipe and cost); the recipe editor opens over it. */}
          <Route path="productos/:id" element={<ProductoPage />}>
            <Route path="receta" element={<RecetaDialogo />} />
          </Route>
        </Route>

        <Route path="*" element={<Navigate to="/" replace />} />
      </Route>
    </Routes>
  )
}
