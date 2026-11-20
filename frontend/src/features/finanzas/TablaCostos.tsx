import { cn } from '../../shared/lib/cn'
import { formatPesos } from '../../shared/lib/dinero'
import { formatFecha } from '../../shared/lib/fechas'
import { direccionDe, type Orden } from '../../shared/lib/orden'
import { ItemMovil, ListaMovil } from '../../shared/ui/ListaMovil'
import { Cabecera, CabeceraOrdenable, CabeceraTabla, Celda, Fila, GrupoFilas, Tabla } from '../../shared/ui/Tabla'
import { AccionesCosto, ConceptoCosto, type Acciones } from './AccionesCosto'
import type { CampoOrdenCostos } from './costosVista'
import { etiquetaCategoria, etiquetaFrecuencia, type CostoFijoFila } from './finanzasApi'

type ListaProps = { lista: CostoFijoFila[]; acciones: Acciones }

type TablaProps = ListaProps & {
  orden: Orden<CampoOrdenCostos>
  onOrdenar: (campo: CampoOrdenCostos) => void
}

function Pesos({ centavos, className }: { centavos: number; className?: string }) {
  return <span className={cn('dinero whitespace-nowrap', className)}>{formatPesos(centavos)}</span>
}

/** From 640px up: the list already filtered and sorted; Concepto, Monto, Por semana and Por mes sort it. */
export function TablaCostos({ lista, acciones, orden, onOrdenar }: TablaProps) {
  const ordenable = (campo: CampoOrdenCostos) => ({
    direccion: direccionDe(orden, campo),
    onOrdenar: () => onOrdenar(campo),
  })
  return (
    <Tabla aria-label="Costos fijos" soloEscritorio>
      <CabeceraTabla>
        <Fila>
          <CabeceraOrdenable lado="principal" {...ordenable('concepto')}>
            Concepto
          </CabeceraOrdenable>
          <Cabecera>Categoría</Cabecera>
          <Cabecera>Frecuencia</Cabecera>
          <CabeceraOrdenable {...ordenable('monto')}>Monto</CabeceraOrdenable>
          <CabeceraOrdenable {...ordenable('semana')}>Por semana</CabeceraOrdenable>
          <CabeceraOrdenable {...ordenable('mes')}>Por mes</CabeceraOrdenable>
          <Cabecera>Acciones</Cabecera>
        </Fila>
      </CabeceraTabla>
      {lista.map((costo) => (
        <GrupoFilas key={costo.id} className={cn(!costo.activo && 'bg-page text-soft')}>
          <Fila>
            <Celda etiqueta="Concepto" lado="principal" className="font-semibold">
              <ConceptoCosto costo={costo} />
            </Celda>
            <Celda etiqueta="Categoría">{etiquetaCategoria[costo.categoria]}</Celda>
            <Celda etiqueta="Frecuencia">{etiquetaFrecuencia[costo.frecuencia]}</Celda>
            <Celda etiqueta="Monto">
              <Pesos centavos={costo.montoActual} />
              <span className="dinero block text-xs text-soft">desde {formatFecha(costo.vigenteDesde)}</span>
            </Celda>
            <Celda etiqueta="Por semana">
              <Pesos centavos={costo.semanal} />
            </Celda>
            <Celda etiqueta="Por mes">
              <Pesos centavos={costo.mensual} className="font-semibold" />
            </Celda>
            <Celda className="py-1">
              <AccionesCosto costo={costo} acciones={acciones} />
            </Celda>
          </Fila>
        </GrupoFilas>
      ))}
    </Tabla>
  )
}

/** Below 640px, the same rows in the same order: concept and amount per month, then category, frequency and the amount as paid. */
export function ListaCostosMovil({ lista, acciones }: ListaProps) {
  return (
    <ListaMovil aria-label="Costos fijos">
      {lista.map((costo) => (
        <ItemMovil key={costo.id} className={cn(!costo.activo && 'bg-page text-soft')}>
          <div className="flex items-start justify-between gap-3">
            <p className="min-w-0 font-semibold break-words">
              <ConceptoCosto costo={costo} />
            </p>
            <p className="shrink-0 text-right">
              <Pesos centavos={costo.mensual} className="text-lg font-semibold" />
              <span className="text-sm text-soft"> /mes</span>
            </p>
          </div>
          <p className="mt-0.5 text-sm text-soft">
            {etiquetaCategoria[costo.categoria]} · {etiquetaFrecuencia[costo.frecuencia]}{' '}
            <Pesos centavos={costo.montoActual} /> · <Pesos centavos={costo.semanal} /> /sem
          </p>
          <div className="mt-2">
            <AccionesCosto costo={costo} acciones={acciones} />
          </div>
        </ItemMovil>
      ))}
    </ListaMovil>
  )
}
