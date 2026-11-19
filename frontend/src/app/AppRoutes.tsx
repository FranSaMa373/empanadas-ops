import { Navigate, Route, Routes } from 'react-router'
import type { Me } from '../api/client'
import { ComprasPage } from '../features/abastecimiento/ComprasPage'
import { DetalleCompraDialogo, EditarCompraDialogo, NuevaCompraDialogo } from '../features/abastecimiento/CompraDialogos'
import { EgresarInsumoDialogo } from '../features/abastecimiento/EgresarInsumoDialogo'
import { InsumoDetalleDialogo } from '../features/abastecimiento/InsumoDetalleDialogo'
import { InsumosPage } from '../features/abastecimiento/InsumosPage'
import { EditarInsumoDialogo, NuevoInsumoDialogo } from '../features/abastecimiento/InsumoDialogo'
import { MovimientosInsumosPage, NuevoMovimientoInsumosDialogo } from '../features/abastecimiento/MovimientosInsumosPage'
import { HomePage } from '../features/inicio/HomePage'
import { MovimientosProductosPage, NuevoMovimientoProductosDialogo } from '../features/productos/MovimientosProductosPage'
import { EditarProductoDialogo, NuevoProductoDialogo } from '../features/productos/ProductoDialogos'
import { ProductoDetalleDialogo } from '../features/productos/ProductoDetalleDialogo'
import { ProductosPage } from '../features/productos/ProductosPage'
import { RecetaDialogo } from '../features/productos/RecetaDialogo'
import { EgresarProductoDialogo, IngresarProductoDialogo } from '../features/productos/StockProductoDialogos'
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
            <Route path=":id" element={<InsumoDetalleDialogo />} />
            <Route path=":id/editar" element={<EditarInsumoDialogo />} />
            <Route path=":id/egresar" element={<EgresarInsumoDialogo />} />
          </Route>
          {/* The "Movimientos" sub-tab is its own page, not a dialog over the list; a static segment
              outranks ":id", so this never opens the detail of supply "movimientos". */}
          <Route path="insumos/movimientos" element={<MovimientosInsumosPage />}>
            <Route path="nuevo" element={<NuevoMovimientoInsumosDialogo />} />
          </Route>
          <Route path="compras" element={<ComprasPage />}>
            <Route path="nueva" element={<NuevaCompraDialogo />} />
            <Route path=":id" element={<DetalleCompraDialogo />} />
            <Route path=":id/editar" element={<EditarCompraDialogo />} />
          </Route>
          <Route path="productos" element={<ProductosPage />}>
            <Route path="nuevo" element={<NuevoProductoDialogo />} />
            <Route path=":id" element={<ProductoDetalleDialogo />} />
            <Route path=":id/editar" element={<EditarProductoDialogo />} />
            <Route path=":id/receta" element={<RecetaDialogo />} />
            <Route path=":id/ingresar" element={<IngresarProductoDialogo />} />
            <Route path=":id/egresar" element={<EgresarProductoDialogo />} />
          </Route>
          {/* A static segment outranks ":id", so this never opens the detail of product "movimientos". */}
          <Route path="productos/movimientos" element={<MovimientosProductosPage />}>
            <Route path="nuevo" element={<NuevoMovimientoProductosDialogo />} />
          </Route>
        </Route>

        <Route path="*" element={<Navigate to="/" replace />} />
      </Route>
    </Routes>
  )
}
