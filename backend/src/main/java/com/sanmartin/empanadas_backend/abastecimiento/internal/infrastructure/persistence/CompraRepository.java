package com.sanmartin.empanadas_backend.abastecimiento.internal.infrastructure.persistence;

import com.sanmartin.empanadas_backend.abastecimiento.internal.domain.Compra;
import com.sanmartin.empanadas_backend.abastecimiento.internal.domain.CompraHistorica;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface CompraRepository extends JpaRepository<Compra, Long> {

    @EntityGraph(attributePaths = {"items", "items.insumo"})
    List<Compra> findAllByOrderByFechaDescIdDesc();

    /** Valid (non-voided) purchase lines of one supply: the input of CostoVigente. */
    @Query("""
            select new com.sanmartin.empanadas_backend.abastecimiento.internal.domain.CompraHistorica(c.fecha, c.id, i.cantidad, i.costoCentavos)
            from CompraItem i join i.compra c
            where i.insumo.id = :insumoId and c.anulada = false
            """)
    List<CompraHistorica> historialValido(@Param("insumoId") Long insumoId);
}
