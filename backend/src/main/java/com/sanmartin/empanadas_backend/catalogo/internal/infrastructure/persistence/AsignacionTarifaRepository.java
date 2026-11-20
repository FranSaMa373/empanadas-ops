package com.sanmartin.empanadas_backend.catalogo.internal.infrastructure.persistence;

import com.sanmartin.empanadas_backend.catalogo.internal.domain.AsignacionTarifa;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AsignacionTarifaRepository extends JpaRepository<AsignacionTarifa, Long> {

    long countByTarifaId(Long tarifaId);
}
