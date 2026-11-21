import { Navigate, Route, Routes } from 'react-router'
import type { Me } from '../api/client'
import { ComprasPage } from '../features/abastecimiento/ComprasPage'
import { DetalleCompraDialogo, EditarCompraDialogo, NuevaCompraDialogo } from '../features/abastecimiento/CompraDialogos'
import { EgresarInsumoDialogo } from '../features/abastecimiento/EgresarInsumoDialogo'
import { InsumoDetalleDialogo } from '../features/abastecimiento/InsumoDetalleDialogo'
import { InsumosPage } from '../features/abastecimiento/InsumosPage'
import { EditarInsumoDialogo, NuevoInsumoDialogo } from '../features/abastecimiento/InsumoDialogo'
import { MovimientosInsumosPage, NuevoMovimientoInsumosDialogo } from '../features/abastecimiento/MovimientosInsumosPage'
import { CambiarTarifaDialogo } from '../features/catalogo/CambiarTarifaDialogo'
import { EditarComboDialogo, NuevoComboDialogo } from '../features/catalogo/ComboDialogos'
import { CombosPage } from '../features/catalogo/CombosPage'
import { CotizarPage } from '../features/catalogo/CotizarPage'
import { MargenesPage } from '../features/catalogo/MargenesPage'
import { EditarTarifaDialogo, NuevaTarifaDialogo } from '../features/catalogo/TarifaDialogos'
import { TarifasPage } from '../features/catalogo/TarifasPage'
import { EditarCostoFijoDialogo, NuevoCostoFijoDialogo } from '../features/finanzas/CostoFijoDialogos'
import { CostosFijosPage } from '../features/finanzas/CostosFijosPage'
import { EquilibrioPage } from '../features/finanzas/EquilibrioPage'
import { CambiarMontoDialogo, CostoFijoDetalleDialogo } from '../features/finanzas/MontoDialogos'
import { HomePage } from '../features/inicio/HomePage'
import { AreaImpresion } from '../features/pedidos/impresion/AreaImpresion'
import { AvisosRechazo } from '../features/pedidos/impresion/AvisosRechazo'
import { TomaPedidoPage } from '../features/pedidos/toma/TomaPedidoPage'
import { CierreCajaPage } from '../features/pedidos/cierre/CierreCajaPage'
import { ComandasPage } from '../features/pedidos/comandas/ComandasPage'
import { imprimirComanda } from '../features/pedidos/impresion/impresora'
import { useColaImpresion } from '../features/pedidos/impresion/useColaImpresion'
import { getComanda } from '../features/pedidos/pedidosApi'
import { mensajeDeError } from '../shared/lib/errores'
import { MovimientosProductosPage, NuevoMovimientoProductosDialogo } from '../features/productos/MovimientosProductosPage'
import { EditarProductoDialogo, NuevoProductoDialogo } from '../features/productos/ProductoDialogos'
import { ProductoDetalleDialogo } from '../features/productos/ProductoDetalleDialogo'
import { ProductosPage } from '../features/productos/ProductosPage'
import { RecetaDialogo } from '../features/productos/RecetaDialogo'
import { EgresarProductoDialogo, IngresarProductoDialogo } from '../features/productos/StockProductoDialogos'
import { AppLayout } from './AppLayout'
import { SoloDuenio } from './SoloDuenio'

/**
 * The Comandas screen (S5) also runs the print queue (S6): the counter PC can stay on this screen and
 * every new comanda still comes out. "Reimprimir" prints the order's comanda again (no stock change).
 * The owner also sets the opening hours from here ("Horario de la jornada", P1; no route needed).
 */
function ComandasConImpresion({ esDuenio }: { esDuenio: boolean }) {
  const { rechazos, descartarRechazos } = useColaImpresion()
  return (
    <>
      <AvisosRechazo rechazos={rechazos} onDescartar={descartarRechazos} />
      <ComandasPage
        esDuenio={esDuenio}
        onReimprimir={(id) =>
          void getComanda(id)
            .then(imprimirComanda)
            .catch((error: unknown) => window.alert(`No se pudo reimprimir: ${mensajeDeError(error)}`))
        }
      />
    </>
  )
}

type Props = {
  usuario: Me
  onLogout: () => Promise<void>
}

/** Only reached with a valid session: App renders LoginPage before this. */
export function AppRoutes({ usuario, onLogout }: Props) {
  return (
    <>
    {/* The print-only area (S2): any screen of the session can print a comanda. */}
    <AreaImpresion />
    <Routes>
      <Route element={<AppLayout usuario={usuario} onLogout={onLogout} />}>
        <Route index element={<HomePage usuario={usuario} />} />

        {/* Atención: staff and owner (D5). */}
        <Route path="pedidos/nuevo" element={<TomaPedidoPage />} />
        <Route path="pedidos" element={<ComandasConImpresion esDuenio={usuario.rol === 'DUENIO'} />} />

        <Route element={<SoloDuenio usuario={usuario} />}>
          <Route path="pedidos/cierre" element={<CierreCajaPage />} />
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
          {/* Catálogo: four sub-tabs, each its own route with its dialogs. */}
          <Route path="catalogo" element={<MargenesPage />}>
            <Route path="productos/:id/tarifa" element={<CambiarTarifaDialogo />} />
          </Route>
          <Route path="catalogo/tarifas" element={<TarifasPage />}>
            <Route path="nueva" element={<NuevaTarifaDialogo />} />
            <Route path=":id/editar" element={<EditarTarifaDialogo />} />
          </Route>
          <Route path="catalogo/combos" element={<CombosPage />}>
            <Route path="nuevo" element={<NuevoComboDialogo />} />
            <Route path=":id/editar" element={<EditarComboDialogo />} />
          </Route>
          <Route path="catalogo/cotizar" element={<CotizarPage />} />
          {/* Costos fijos: the list with its dialogs, and the break-even tab (a static segment outranks ":id"). */}
          <Route path="costos-fijos" element={<CostosFijosPage />}>
            <Route path="nuevo" element={<NuevoCostoFijoDialogo />} />
            <Route path=":id" element={<CostoFijoDetalleDialogo />} />
            <Route path=":id/editar" element={<EditarCostoFijoDialogo />} />
            <Route path=":id/monto" element={<CambiarMontoDialogo />} />
          </Route>
          <Route path="costos-fijos/equilibrio" element={<EquilibrioPage />} />
        </Route>

        <Route path="*" element={<Navigate to="/" replace />} />
      </Route>
    </Routes>
    </>
  )
}
