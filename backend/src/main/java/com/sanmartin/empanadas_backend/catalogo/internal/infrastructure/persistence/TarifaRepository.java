package com.sanmartin.empanadas_backend.catalogo.internal.infrastructure.persistence;

import com.sanmartin.empanadas_backend.catalogo.internal.domain.Tarifa;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;

public interface TarifaRepository extends JpaRepository<Tarifa, Long> {

    boolean existsByNombreIgnoreCase(String nombre);

    boolean existsByNombreIgnoreCaseAndIdNot(String nombre, Long id);

    /** Común first, then by name. */
    @Query("select t from Tarifa t order by t.comun desc, lower(t.nombre), t.id")
    List<Tarifa> findAllOrdenadas();

    /** The seeded default (V14); always exists. */
    @Query("select t from Tarifa t where t.comun = true")
    Tarifa findComun();
}
