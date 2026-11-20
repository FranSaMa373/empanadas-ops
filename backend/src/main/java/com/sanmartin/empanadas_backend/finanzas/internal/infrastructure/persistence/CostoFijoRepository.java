package com.sanmartin.empanadas_backend.finanzas.internal.infrastructure.persistence;

import com.sanmartin.empanadas_backend.finanzas.internal.domain.CostoFijo;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface CostoFijoRepository extends JpaRepository<CostoFijo, Long> {

    boolean existsByConceptoIgnoreCase(String concepto);

    boolean existsByConceptoIgnoreCaseAndIdNot(String concepto, Long id);

    /**
     * With their amounts in the same query, by concept; {@code activo} null = all. No {@code distinct}:
     * Hibernate already returns each root once, and Postgres rejects it with an order by lower().
     */
    @Query("""
            select c from CostoFijo c left join fetch c.montos
            where :activo is null or c.activo = :activo
            order by lower(c.concepto), c.id""")
    List<CostoFijo> findConMontos(@Param("activo") Boolean activo);

    @Query("select c from CostoFijo c left join fetch c.montos where c.id = :id")
    Optional<CostoFijo> findConMontos(@Param("id") Long id);
}
