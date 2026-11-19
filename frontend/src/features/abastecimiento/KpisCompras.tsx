import { formatPesos } from '../../shared/lib/dinero'
import { formatFecha } from '../../shared/lib/fechas'
import { Kpi, GrillaKpis } from '../../shared/ui/Kpi'
import { IconoBaja, IconoCalendario, IconoCompras, IconoMoneda, IconoPersonas, IconoSube } from '../../shared/ui/icons'
import { ejemploKpisCompras } from '../inicio/datosDeEjemplo'

const porcentaje = new Intl.NumberFormat('es-AR', { maximumFractionDigits: 1, signDisplay: 'exceptZero' })

/** TEMPORARY: fixed example figures until the metrics endpoint exists (see datosDeEjemplo.ts). */
export function KpisDeEjemplo() {
  const ejemplo = ejemploKpisCompras
  return (
    <GrillaKpis>
      <Kpi
        etiqueta="Gastado este mes"
        valor={formatPesos(ejemplo.gastadoMesCentavos)}
        icono={<IconoMoneda className="size-4.5" />}
        detalle={<Variacion variacion={ejemplo.variacion} />}
        ejemplo
      />
      <Kpi
        etiqueta="Compras este mes"
        valor={String(ejemplo.comprasMes)}
        icono={<IconoCompras className="size-4.5" />}
        detalle="Sin contar las anuladas"
        ejemplo
      />
      <Kpi
        etiqueta="Proveedores este mes"
        valor={String(ejemplo.proveedoresMes)}
        icono={<IconoPersonas className="size-4.5" />}
        detalle="Distintos, según las compras cargadas"
        ejemplo
      />
      <Kpi
        etiqueta="Última compra"
        valor={formatFecha(ejemplo.ultima.fecha)}
        icono={<IconoCalendario className="size-4.5" />}
        detalle={`${formatPesos(ejemplo.ultima.totalCentavos)} · ${ejemplo.ultima.proveedor}`}
        ejemplo
      />
    </GrillaKpis>
  )
}

/** Change vs last month. */
function Variacion({ variacion }: { variacion: number }) {
  const Flecha = variacion < 0 ? IconoBaja : IconoSube
  return (
    <span className="inline-flex items-center gap-1">
      {variacion !== 0 && <Flecha className="size-3.5" />}
      <span className="dinero font-semibold text-ink">{variacion === 0 ? '0 %' : `${porcentaje.format(variacion)} %`}</span>
      vs. mes anterior
    </span>
  )
}
