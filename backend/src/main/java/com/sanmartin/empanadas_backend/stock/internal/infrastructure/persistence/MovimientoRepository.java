package com.sanmartin.empanadas_backend.stock.internal.infrastructure.persistence;

import com.sanmartin.empanadas_backend.stock.internal.application.query.FilaMovimiento;
import com.sanmartin.empanadas_backend.stock.internal.domain.Movimiento;
import com.sanmartin.empanadas_backend.stock.internal.domain.OrigenMovimiento;
import com.sanmartin.empanadas_backend.stock.internal.domain.TipoItem;
import com.sanmartin.empanadas_backend.stock.internal.domain.TipoMovimiento;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface MovimientoRepository extends JpaRepository<Movimiento, Long> {

    boolean existsByTipoItemAndItemId(TipoItem tipoItem, Long itemId);

    /**
     * One page of movements of one item type. {@code itemId}, {@code tipo} and {@code origen} are
     * optional (null = no filter; coalesce rather than "is null", see CompraRepository.search). The
     * order comes from the {@link Pageable}'s sort (a whitelist, see {@code OrdenMovimiento}).
     */
    @Query(value = """
            select new com.sanmartin.empanadas_backend.stock.internal.application.query.FilaMovimiento(
                       m.id, m.registradoEn, m.tipoItem, m.itemId, m.tipo, m.origen, m.cantidad, m.solicitada,
                       m.saldo, m.compraId, m.compraCodigo, m.loteId, m.motivo, m.registradoPor)
            from Movimiento m
            where m.tipoItem = :tipoItem
              and m.itemId = coalesce(:itemId, m.itemId)
              and m.tipo = coalesce(:tipo, m.tipo)
              and m.origen = coalesce(:origen, m.origen)
            """,
            countQuery = """
            select count(m)
            from Movimiento m
            where m.tipoItem = :tipoItem
              and m.itemId = coalesce(:itemId, m.itemId)
              and m.tipo = coalesce(:tipo, m.tipo)
              and m.origen = coalesce(:origen, m.origen)
            """)
    Page<FilaMovimiento> search(@Param("tipoItem") TipoItem tipoItem,
                                @Param("itemId") Long itemId,
                                @Param("tipo") TipoMovimiento tipo,
                                @Param("origen") OrigenMovimiento origen,
                                Pageable pageable);
}
