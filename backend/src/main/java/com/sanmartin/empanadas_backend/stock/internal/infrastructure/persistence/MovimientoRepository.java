package com.sanmartin.empanadas_backend.stock.internal.infrastructure.persistence;

import com.sanmartin.empanadas_backend.stock.internal.application.query.FilaMovimiento;
import com.sanmartin.empanadas_backend.stock.internal.domain.ItemStock;
import com.sanmartin.empanadas_backend.stock.internal.domain.Movimiento;
import com.sanmartin.empanadas_backend.stock.internal.domain.OrigenMovimiento;
import com.sanmartin.empanadas_backend.stock.internal.domain.TipoItem;
import com.sanmartin.empanadas_backend.stock.internal.domain.TipoMovimiento;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.Set;

/**
 * A conscious shortcut of the aggregate: the {@code Stock} owns its movements but does not map
 * them as a collection, because the history only grows and loading it to append one line would
 * be absurd. The stock fabricates each movement and this repository only appends it ({@code save})
 * or reads pages for the screens. Nothing here updates or deletes ({@code Movimiento} is
 * {@code @Immutable}).
 */
public interface MovimientoRepository extends JpaRepository<Movimiento, Long> {

    boolean existsByItem(ItemStock item);

    /** Whether an order already has a movement of this origin (StockDePedidos' idempotency). */
    boolean existsByPedidoIdAndOrigen(Long pedidoId, OrigenMovimiento origen);

    /** The movements of an order with these origins, in ledger order. */
    @Query("select m from Movimiento m where m.pedidoId = :pedidoId and m.origen in :origenes order by m.id")
    List<Movimiento> deUnPedido(@Param("pedidoId") Long pedidoId, @Param("origenes") Collection<OrigenMovimiento> origenes);

    /** The ids, among {@code itemIds}, of the items of this type with at least one movement. */
    @Query("select distinct m.item.itemId from Movimiento m where m.item.tipo = :tipoItem and m.item.itemId in :itemIds")
    Set<Long> itemsConMovimientos(@Param("tipoItem") TipoItem tipoItem, @Param("itemIds") Collection<Long> itemIds);

    /**
     * One page of movements of one item type. {@code itemId}, {@code tipo} and {@code origen} are
     * optional (null = no filter; coalesce rather than "is null", see CompraRepository.search). The
     * order comes from the {@link Pageable}'s sort (a whitelist, see {@code OrdenMovimiento}).
     */
    @Query(value = """
            select new com.sanmartin.empanadas_backend.stock.internal.application.query.FilaMovimiento(
                       m.id, m.registradoEn, m.item.tipo, m.item.itemId, m.tipo, m.origen, m.cantidad, m.solicitada,
                       m.saldo, m.compraId, m.compraCodigo, m.loteId, m.motivo, m.registradoPor, m.costoUnitario)
            from Movimiento m
            where m.item.tipo = :tipoItem
              and m.item.itemId = coalesce(:itemId, m.item.itemId)
              and m.tipo = coalesce(:tipo, m.tipo)
              and m.origen = coalesce(:origen, m.origen)
            """,
            countQuery = """
            select count(m)
            from Movimiento m
            where m.item.tipo = :tipoItem
              and m.item.itemId = coalesce(:itemId, m.item.itemId)
              and m.tipo = coalesce(:tipo, m.tipo)
              and m.origen = coalesce(:origen, m.origen)
            """)
    Page<FilaMovimiento> search(@Param("tipoItem") TipoItem tipoItem,
                                @Param("itemId") Long itemId,
                                @Param("tipo") TipoMovimiento tipo,
                                @Param("origen") OrigenMovimiento origen,
                                Pageable pageable);
}
