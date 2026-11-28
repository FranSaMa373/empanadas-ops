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

    /** Abbreviation printed in the comanda ("JyQ"); null = the comanda uses {@link #nombre}. */
    @Column(name = "nombre_corto")
    private String nombreCorto;

    /** Position of the product's row in the comanda, from 1. Ties (concurrent creations) sort by name. */
    @Column(name = "orden_comanda", nullable = false)
    private int ordenComanda;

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

    /** Most letters of a short name: it must fit a cell of the 80 mm comanda grid (D6). */
    public static final int NOMBRE_CORTO_MAXIMO = 12;

    /** @param ordenComanda where it goes in the comanda; the service puts new products last */
    public Producto(String nombre, String nombreCorto, int ordenComanda) {
        this.nombre = normalizar(nombre);
        this.nombreCorto = normalizarCorto(nombreCorto);
        this.ordenComanda = exigirOrden(ordenComanda);
    }

    public Optional<Receta> getReceta() {
        return Optional.ofNullable(receta);
    }

    /**
     * Both names at once: either both are valid and change, or nothing changes.
     * Uniqueness of the name needs the database and is checked by the service.
     */
    public void rename(String nombre, String nombreCorto) {
        String nuevo = normalizar(nombre);
        String nuevoCorto = normalizarCorto(nombreCorto);
        this.nombre = nuevo;
        this.nombreCorto = nuevoCorto;
    }

    /** Puts the product's row at this position of the comanda (the service renumbers all of them). */
    public void moveInComanda(int orden) {
        this.ordenComanda = exigirOrden(orden);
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

    /** Trimmed; blank = no short name. Counts letters (code points), like the database's char_length. */
    private static String normalizarCorto(String nombreCorto) {
        if (nombreCorto == null || nombreCorto.isBlank()) {
            return null;
        }
        String corto = nombreCorto.strip();
        if (corto.codePointCount(0, corto.length()) > NOMBRE_CORTO_MAXIMO) {
            throw new DatoInvalidoException("El nombre corto puede tener hasta %d letras".formatted(NOMBRE_CORTO_MAXIMO));
        }
        return corto;
    }

    private static int exigirOrden(int orden) {
        if (orden < 1) {
            throw new DatoInvalidoException("El orden en la comanda debe ser al menos 1");
        }
        return orden;
    }
}
