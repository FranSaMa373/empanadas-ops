package com.sanmartin.empanadas_backend.pedidos.internal.infrastructure.persistence;

import com.sanmartin.empanadas_backend.pedidos.internal.domain.EstadoPedido;
import com.sanmartin.empanadas_backend.pedidos.internal.domain.MedioPago;
import com.sanmartin.empanadas_backend.pedidos.internal.domain.Pedido;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public interface PedidoRepository extends JpaRepository<Pedido, Long> {

    /**
     * SELECT … FOR UPDATE: the transitions of one order run one after the other, and the stock of
     * an order is taken or given back under this lock (the stock port asks its callers to serialize).
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select p from Pedido p where p.id = :id")
    Optional<Pedido> lockById(@Param("id") Long id);

    /** Lines and combos load in batches (@BatchSize) when read. */
    @Query("select p from Pedido p where p.fecha = :fecha order by p.numeroDelDia")
    List<Pedido> findDelDia(@Param("fecha") LocalDate fecha);

    /**
     * The print queue: oldest first, never printed. An order that went back to TOMADO (S2) was
     * already printed and does not come out again by itself.
     */
    @Query("""
            select p from Pedido p where p.fecha = :fecha and p.estado = :estado and p.impresoEn is null
            order by p.id""")
    List<Pedido> findDelDiaSinImprimirEnEstado(@Param("fecha") LocalDate fecha, @Param("estado") EstadoPedido estado);

    /** What the paid orders of a day add up to by method, cancelled ones excluded. Centavos. */
    @Query("""
            select coalesce(sum(p.total), 0) from Pedido p
            where p.fecha = :fecha and p.medioPago = :medio
              and p.pago = com.sanmartin.empanadas_backend.pedidos.internal.domain.EstadoPago.PAGADO
              and p.estado <> com.sanmartin.empanadas_backend.pedidos.internal.domain.EstadoPedido.CANCELADO""")
    long sumaCobrada(@Param("fecha") LocalDate fecha, @Param("medio") MedioPago medio);
}
