package com.sanmartin.empanadas_backend.productos.internal.domain;

import com.sanmartin.empanadas_backend.shared.exception.ConflictoException;
import com.sanmartin.empanadas_backend.shared.exception.DatoInvalidoException;
import com.sanmartin.empanadas_backend.shared.persistence.Auditable;
import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

/**
 * The empanada (a flavour). What is sold (unit, dozen, promo) is a different thing, in the catalogue.
 * Aggregate root: the recipe and its ingredients are only changed through this class.
 */
@Getter
@Entity
@Table(name = "producto")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Producto extends Auditable {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private String nombre;

    @Column(nullable = false)
    private boolean activo = true;

    /**
     * Set on every recipe change. Besides being useful to show, it makes the product row itself
     * change, so {@link #version} also protects the recipe against concurrent edits (changing only
     * child rows would not bump the parent's version).
     */
    @Column(name = "receta_actualizada_en")
    private Instant recetaActualizadaEn;

    @Version
    private long version;

    /**
     * Inverse side of a shared-key one-to-one. Hibernate cannot make it lazy without bytecode
     * enhancement (it must query to know whether it is null), so the service loads it with a fetch
     * join, and only for the detail and commands; the list uses projections and never loads it.
     */
    @Getter(AccessLevel.NONE)
    @OneToOne(mappedBy = "producto", cascade = CascadeType.ALL, orphanRemoval = true)
    private Receta receta;

    public Producto(String nombre) {
        this.nombre = normalizar(nombre);
    }

    public Optional<Receta> getReceta() {
        return Optional.ofNullable(receta);
    }

    /** Uniqueness needs the database and is checked by the service. */
    public void rename(String nombre) {
        this.nombre = normalizar(nombre);
    }

    /** Soft delete: kept with its recipe, hidden from the list unless asked for. */
    public void deactivate() {
        if (!activo) {
            throw new ConflictoException("El producto '%s' ya está inactivo".formatted(nombre));
        }
        activo = false;
    }

    public void activate() {
        if (activo) {
            throw new ConflictoException("El producto '%s' ya está activo".formatted(nombre));
        }
        activo = true;
    }

    /** Creates the recipe or replaces its content. Whether the supplies exist is checked by the service. */
    public void defineReceta(int rinde, List<LineaReceta> lineas, Instant ahora) {
        exigirActivo();
        if (receta == null) {
            receta = new Receta(this, rinde, lineas);
        } else {
            receta.replace(rinde, lineas);
        }
        recetaActualizadaEn = ahora;
    }

    public void removeReceta(Instant ahora) {
        exigirActivo();
        if (receta == null) {
            throw new ConflictoException("El producto '%s' no tiene receta".formatted(nombre));
        }
        receta = null; // orphanRemoval deletes it and, by cascade, its ingredients
        recetaActualizadaEn = ahora;
    }

    private void exigirActivo() {
        if (!activo) {
            throw new ConflictoException("El producto '%s' está inactivo".formatted(nombre));
        }
    }

    private static String normalizar(String nombre) {
        if (nombre == null || nombre.isBlank()) {
            throw new DatoInvalidoException("El nombre es obligatorio");
        }
        return nombre.strip();
    }
}
