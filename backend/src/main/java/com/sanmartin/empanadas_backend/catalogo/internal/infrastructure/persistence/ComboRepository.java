package com.sanmartin.empanadas_backend.catalogo.internal.infrastructure.persistence;

import com.sanmartin.empanadas_backend.catalogo.internal.domain.Combo;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface ComboRepository extends JpaRepository<Combo, Long> {

    boolean existsByNombreIgnoreCase(String nombre);

    boolean existsByNombreIgnoreCaseAndIdNot(String nombre, Long id);

    /** With their tarifas and days in the same query: the catalog shows all combos at once. */
    @Query("select c from Combo c left join fetch c.tarifaIds left join fetch c.dias order by lower(c.nombre), c.id")
    List<Combo> findAllConTarifas();

    @Query("select count(c) from Combo c where c.activo = true and :tarifaId member of c.tarifaIds")
    long countActivosQueAdmiten(@Param("tarifaId") Long tarifaId);
}
