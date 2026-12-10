import { useQueryClient } from '@tanstack/react-query'
import { Navigate, Route, Routes, useLocation, useParams } from 'react-router'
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
import { NegocioPage } from '../features/configuracion/NegocioPage'
import { PedidosConfigPage } from '../features/configuracion/PedidosConfigPage'
import { HomePage } from '../features/inicio/HomePage'
import { MiCuentaPage } from '../features/usuarios/MiCuentaPage'
import {
  AliasUsuarioDialogo,
  ContraseniaUsuarioDialogo,
  NuevoUsuarioDialogo,
  RolUsuarioDialogo,
} from '../features/usuarios/UsuarioDialogos'
import { UsuariosPage } from '../features/usuarios/UsuariosPage'
import { AreaImpresion } from '../features/pedidos/impresion/AreaImpresion'
import { AvisosRechazo } from '../features/pedidos/impresion/AvisosRechazo'
import { TomaPedidoDialogo } from '../features/pedidos/toma/TomaPedidoDialogo'
import { CierreCajaPage } from '../features/pedidos/cierre/CierreCajaPage'
import { ComandasPage } from '../features/pedidos/comandas/ComandasPage'
import { imprimirComanda } from '../features/pedidos/impresion/impresora'
import { useColaImpresion } from '../features/pedidos/impresion/useColaImpresion'
import { getComanda } from '../features/pedidos/pedidosApi'
import { clavesPedidos } from '../features/pedidos/queries'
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
 * The Pedidos screen (S5, S10) also runs the print queue (S6): the counter PC can stay on this screen,
 * with or without the "Tomar pedido" dialog open on top, and every new comanda still comes out.
 * "Reimprimir" prints the order's comanda again (no stock change); "Imprimir" on a card still in
 * Tomado prints it and marks it printed, and the board moves it to En preparación right away.
 */
function PedidosConImpresion() {
  const { rechazos, descartarRechazos } = useColaImpresion()
  const queryClient = useQueryClient()
  return (
    <>
      <AvisosRechazo rechazos={rechazos} onDescartar={descartarRechazos} />
      <ComandasPage
        onReimprimir={(id) =>
          void getComanda(id)
            .then(imprimirComanda)
            .then(() => queryClient.invalidateQueries({ queryKey: clavesPedidos.todos }))
            .catch((error: unknown) => window.alert(`No se pudo reimprimir: ${mensajeDeError(error)}`))
        }
      />
    </>
  )
}

/** Old URLs of Costos fijos (before Configuración, S9): same sub-path and query under the new home. */
function RedirigirCostosFijos() {
  const { search, hash } = useLocation()
  const resto = useParams()['*']
  return <Navigate to={{ pathname: `/configuracion/costos-fijos${resto ? `/${resto}` : ''}`, search, hash }} replace />
}

/** An old URL (or a section's root) to its new home, keeping the query and the hash (S14). */
function Redirigir({ a }: { a: string }) {
  const { search, hash } = useLocation()
  return <Navigate to={{ pathname: a, search, hash }} replace />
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
        {/* Mi cuenta (S5): alias and own password, every user. */}
        <Route path="cuenta" element={<MiCuentaPage usuario={usuario} />} />

        {/* Atención: staff and owner (D5). */}
        <Route path="pedidos" element={<PedidosConImpresion />}>
          <Route path="nuevo" element={<TomaPedidoDialogo />} />
        </Route>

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
          {/* Finanzas (S14): Cierre de caja and Equilibrio as sub-tabs. */}
          <Route path="finanzas" element={<Redirigir a="/finanzas/cierre" />} />
          <Route path="finanzas/cierre" element={<CierreCajaPage />} />
          <Route path="finanzas/equilibrio" element={<EquilibrioPage />} />
          {/* Configuración (S9): Negocio, Pedidos (this device's sound reminder, S3), and Costos fijos with its dialogs. */}
          <Route path="configuracion" element={<NegocioPage />} />
          <Route path="configuracion/pedidos" element={<PedidosConfigPage />} />
          <Route path="configuracion/costos-fijos" element={<CostosFijosPage />}>
            <Route path="nuevo" element={<NuevoCostoFijoDialogo />} />
            <Route path=":id" element={<CostoFijoDetalleDialogo />} />
            <Route path=":id/editar" element={<EditarCostoFijoDialogo />} />
            <Route path=":id/monto" element={<CambiarMontoDialogo />} />
          </Route>
          {/* Usuarios (S4, S5): owner only, like the rest of Configuración; the backend answers 403 anyway. */}
          <Route path="configuracion/usuarios" element={<UsuariosPage yo={usuario.id} />}>
            <Route path="nuevo" element={<NuevoUsuarioDialogo />} />
            <Route path=":id/alias" element={<AliasUsuarioDialogo />} />
            <Route path=":id/rol" element={<RolUsuarioDialogo yo={usuario.id} />} />
            <Route path=":id/contrasenia" element={<ContraseniaUsuarioDialogo yo={usuario.id} />} />
          </Route>
          {/* Old URLs (a static segment outranks the splat). */}
          <Route path="pedidos/cierre" element={<Redirigir a="/finanzas/cierre" />} />
          <Route path="equilibrio" element={<Redirigir a="/finanzas/equilibrio" />} />
          <Route path="costos-fijos/equilibrio" element={<Redirigir a="/finanzas/equilibrio" />} />
          <Route path="costos-fijos/*" element={<RedirigirCostosFijos />} />
        </Route>

        <Route path="*" element={<Navigate to="/" replace />} />
      </Route>
    </Routes>
    </>
  )
}
