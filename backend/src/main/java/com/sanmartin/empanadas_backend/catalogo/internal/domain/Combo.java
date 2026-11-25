package com.sanmartin.empanadas_backend.catalogo.internal.domain;

import com.sanmartin.empanadas_backend.shared.exception.ConflictoException;
import com.sanmartin.empanadas_backend.shared.exception.DatoInvalidoException;
import com.sanmartin.empanadas_backend.shared.persistence.Auditable;
import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.DayOfWeek;
import java.time.format.TextStyle;
import java.util.Collection;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * A fixed number of empanadas at a fixed price, built by the owner ("2 docenas y media con lomo").
 * The tarifas it admits say which empanadas can go in it; its days say on which weekdays the
 * automatic price may use it (none = every day, ajustes S12).
 */
@Getter
@Entity
@Table(name = "combo")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Combo extends Auditable {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private String nombre;

    @Column(nullable = false)
    private int cantidad;

    /** Centavos. */
    @Column(nullable = false)
    private long precio;

    @ElementCollection
    @CollectionTable(name = "combo_tarifa", joinColumns = @JoinColumn(name = "combo_id"))
    @Column(name = "tarifa_id")
    private Set<Long> tarifaIds = new HashSet<>();

    /** Empty = every day. */
    @ElementCollection
    @CollectionTable(name = "combo_dia", joinColumns = @JoinColumn(name = "combo_id"))
    @Column(name = "dia")
    @Convert(converter = DiaSemanaConverter.class)
    private Set<DayOfWeek> dias = new HashSet<>();

    @Column(nullable = false)
    private boolean activo = true;

    @Version
    private long version;

    /**
     * Whether the tarifas exist and are active is checked by the service.
     *
     * @param dias null or empty = every day
     */
    public Combo(String nombre, Integer cantidad, Long precio, Collection<Long> tarifaIds, List<DayOfWeek> dias) {
        update(nombre, cantidad, precio, tarifaIds, dias);
    }

    /** Nothing changes when a rule fails. @param dias null or empty = every day */
    public void update(String nombre, Integer cantidad, Long precio, Collection<Long> tarifaIds,
                       List<DayOfWeek> dias) {
        if (nombre == null || nombre.isBlank()) {
            throw new DatoInvalidoException("El nombre es obligatorio");
        }
        if (cantidad == null || cantidad <= 0) {
            throw new DatoInvalidoException("La cantidad de empanadas tiene que ser mayor a 0");
        }
        if (precio == null || precio <= 0) {
            throw new DatoInvalidoException("El precio tiene que ser mayor a 0");
        }
        if (tarifaIds == null || tarifaIds.isEmpty()) {
            throw new DatoInvalidoException("El combo tiene que admitir al menos una tarifa");
        }
        Set<DayOfWeek> nuevosDias = diasValidos(dias);
        this.nombre = nombre.strip();
        this.cantidad = cantidad;
        this.precio = precio;
        this.tarifaIds.clear();
        this.tarifaIds.addAll(tarifaIds);
        this.dias.clear();
        this.dias.addAll(nuevosDias);
    }

    /** Whether the automatic price may use it on that weekday: always when it has no days. */
    public boolean aplicaEl(DayOfWeek dia) {
        return dias.isEmpty() || dias.contains(dia);
    }

    private static Set<DayOfWeek> diasValidos(List<DayOfWeek> dias) {
        Set<DayOfWeek> unicos = EnumSet.noneOf(DayOfWeek.class);
        if (dias == null) {
            return unicos;
        }
        for (DayOfWeek dia : dias) {
            if (dia == null) {
                throw new DatoInvalidoException("Falta el día");
            }
            if (!unicos.add(dia)) {
                throw new DatoInvalidoException("El %s está repetido"
                        .formatted(dia.getDisplayName(TextStyle.FULL, Locale.forLanguageTag("es-AR"))));
            }
        }
        return unicos;
    }

    public boolean admite(Long tarifaId) {
        return tarifaIds.contains(tarifaId);
    }

    public void deactivate() {
        if (!activo) {
            throw new ConflictoException("El combo '%s' ya está inactivo".formatted(nombre));
        }
        activo = false;
    }

    public void activate() {
        if (activo) {
            throw new ConflictoException("El combo '%s' ya está activo".formatted(nombre));
        }
        activo = true;
    }
}
