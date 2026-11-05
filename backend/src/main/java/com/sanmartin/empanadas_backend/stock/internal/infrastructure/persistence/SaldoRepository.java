package com.sanmartin.empanadas_backend.stock.internal.infrastructure.persistence;

import com.sanmartin.empanadas_backend.stock.internal.application.query.SaldoItem;
import com.sanmartin.empanadas_backend.stock.internal.domain.ItemStock;
import com.sanmartin.empanadas_backend.stock.internal.domain.Saldo;
import com.sanmartin.empanadas_backend.stock.internal.domain.TipoItem;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;

public interface SaldoRepository extends JpaRepository<Saldo, ItemStock> {

    /**
     * Creates the row at 0 if it does not exist yet, so there is always a row to lock: two first
     * movements of the same item at the same time would otherwise both insert. ON CONFLICT makes
     * the second insert wait for the first and then do nothing.
     */
    @Modifying
    @Query(value = """
            INSERT INTO saldo_stock (tipo_item, item_id, cantidad) VALUES (:tipo, :itemId, 0)
            ON CONFLICT DO NOTHING
            """, nativeQuery = true)
    void createIfMissing(@Param("tipo") String tipo, @Param("itemId") Long itemId);

    /**
     * SELECT ... FOR UPDATE: two movements of the same item run one after the other.
     * Ordered by id; callers lock PRODUCTO rows before INSUMO rows, so every transaction takes
     * its locks in the same order (no deadlock).
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select s from Saldo s where s.item.tipo = :tipo and s.item.itemId in :ids order by s.item.itemId")
    List<Saldo> lockByIds(@Param("tipo") TipoItem tipo, @Param("ids") Collection<Long> ids);

    @Query("""
            select new com.sanmartin.empanadas_backend.stock.internal.application.query.SaldoItem(s.item.itemId, s.cantidad)
            from Saldo s
            where s.item.tipo = :tipo
            order by s.item.itemId
            """)
    List<SaldoItem> findSaldos(@Param("tipo") TipoItem tipo);

    @Query("""
            select new com.sanmartin.empanadas_backend.stock.internal.application.query.SaldoItem(s.item.itemId, s.cantidad)
            from Saldo s
            where s.item.tipo = :tipo and s.item.itemId in :ids
            order by s.item.itemId
            """)
    List<SaldoItem> findSaldos(@Param("tipo") TipoItem tipo, @Param("ids") Collection<Long> ids);
}
