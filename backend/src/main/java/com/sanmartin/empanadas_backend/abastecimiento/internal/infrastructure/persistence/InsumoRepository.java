package com.sanmartin.empanadas_backend.abastecimiento.internal.infrastructure.persistence;

import com.sanmartin.empanadas_backend.abastecimiento.CostoInsumo;
import com.sanmartin.empanadas_backend.abastecimiento.internal.domain.Insumo;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;

public interface InsumoRepository extends JpaRepository<Insumo, Long> {

    boolean existsByNombreIgnoreCase(String nombre);

    /** Uniqueness when renaming: the supply being renamed does not collide with itself. */
    boolean existsByNombreIgnoreCaseAndIdNot(String nombre, Long id);

    /** {@code activo}: true = active only, false = inactive only, null = both. */
    @Query("select i from Insumo i where i.activo = coalesce(:activo, i.activo) order by i.nombre")
    List<Insumo> findAllByActivo(@Param("activo") Boolean activo);

    /** Projection straight into the public record: no managed entities for a read-only answer. */
    @Query("""
            select new com.sanmartin.empanadas_backend.abastecimiento.CostoInsumo(
                       i.id, i.nombre, i.unidadBase, i.costoUnitario, i.activo)
            from Insumo i
            where i.id in :ids
            """)
    List<CostoInsumo> findCostos(@Param("ids") Collection<Long> ids);

    /**
     * SELECT ... FOR UPDATE: two purchases touching the same supply run one after
     * the other, so neither computes the cached cost from a stale history.
     * Ordered by id so concurrent transactions lock rows in the same order (no deadlock).
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select i from Insumo i where i.id in :ids order by i.id")
    List<Insumo> lockByIds(@Param("ids") Collection<Long> ids);
}
