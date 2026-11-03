package com.sanmartin.empanadas_backend.abastecimiento.internal.infrastructure.persistence;

import com.sanmartin.empanadas_backend.abastecimiento.internal.domain.Compra;
import com.sanmartin.empanadas_backend.abastecimiento.internal.domain.CompraHistorica;
import org.springframework.data.jpa.repository.EntityGraph;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface CompraRepository extends JpaRepository<Compra, Long> {

    @EntityGraph(attributePaths = {"items", "items.insumo"})
    List<Compra> findAllByOrderByFechaDescIdDesc();

    /** Next business code (V8). A sequence is safe under concurrency and never hands out a code twice. */
    @Query(value = "SELECT nextval('compra_codigo_seq')", nativeQuery = true)
    long nextCodigo();

    /** SELECT ... FOR UPDATE: two simultaneous voids of the same purchase run one after the other. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select c from Compra c where c.id = :id")
    Optional<Compra> bloquear(@Param("id") Long id);

    /** Valid (non-voided) purchase lines of one supply: the input of CostoVigente. */
    @Query("""
            select new com.sanmartin.empanadas_backend.abastecimiento.internal.domain.CompraHistorica(c.fecha, c.id, i.cantidad, i.costoCentavos)
            from CompraItem i join i.compra c
            where i.insumo.id = :insumoId and c.anulada = false
            """)
    List<CompraHistorica> historialValido(@Param("insumoId") Long insumoId);
}
