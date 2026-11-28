package com.sanmartin.empanadas_backend.pedidos.internal.infrastructure.persistence;

import com.sanmartin.empanadas_backend.pedidos.internal.domain.CierreCaja;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDate;
import java.util.Optional;

public interface CierreCajaRepository extends JpaRepository<CierreCaja, Long> {

    Optional<CierreCaja> findByFecha(LocalDate fecha);

    boolean existsByFecha(LocalDate fecha);
}
