package com.sanmartin.empanadas_backend.productos.internal.infrastructure.persistence;

import com.sanmartin.empanadas_backend.productos.internal.application.query.FilaProducto;
import com.sanmartin.empanadas_backend.productos.internal.application.query.LineaCosto;
import com.sanmartin.empanadas_backend.productos.internal.domain.Producto;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface ProductoRepository extends JpaRepository<Producto, Long> {

    boolean existsByNombreIgnoreCase(String nombre);

    boolean existsByNombreIgnoreCaseAndIdNot(String nombre, Long id);

    /**
     * One page of rows, filtered and sorted in the database; the recipe is not loaded.
     * The order comes from the {@link Pageable}'s sort (see {@code OrdenProducto}).
     */
    @Query(value = """
            select new com.sanmartin.empanadas_backend.productos.internal.application.query.FilaProducto(
                       p.id, p.nombre, p.nombreCorto, p.ordenComanda, p.activo)
            from Producto p
            where p.activo = coalesce(:activo, p.activo)
              and (:patron is null or lower(p.nombre) like :patron escape '\\')
            """,
            countQuery = """
            select count(p)
            from Producto p
            where p.activo = coalesce(:activo, p.activo)
              and (:patron is null or lower(p.nombre) like :patron escape '\\')
            """)
    Page<FilaProducto> search(@Param("activo") Boolean activo, @Param("patron") String patron, Pageable pageable);

    /** Id, name and status of the given products (names for other modules), no recipe loaded. */
    @Query("""
            select new com.sanmartin.empanadas_backend.productos.internal.application.query.FilaProducto(
                       p.id, p.nombre, p.nombreCorto, p.ordenComanda, p.activo)
            from Producto p
            where p.id in :ids
            """)
    List<FilaProducto> findFilas(@Param("ids") Collection<Long> ids);

    /** Id, name and status of every active product, by name (the catalog lists all of them). */
    @Query("""
            select new com.sanmartin.empanadas_backend.productos.internal.application.query.FilaProducto(
                       p.id, p.nombre, p.nombreCorto, p.ordenComanda, p.activo)
            from Producto p
            where p.activo = true
            order by lower(p.nombre), p.id
            """)
    List<FilaProducto> findActivas();

    /** The rows of the comanda: active products in comanda order (ties, from concurrent creations, by name). */
    @Query("""
            select new com.sanmartin.empanadas_backend.productos.internal.application.query.FilaProducto(
                       p.id, p.nombre, p.nombreCorto, p.ordenComanda, p.activo)
            from Producto p
            where p.activo = true
            order by p.ordenComanda, lower(p.nombre), p.id
            """)
    List<FilaProducto> findComanda();

    /** Every product, active first and each group in comanda order: what a reorder renumbers. */
    @Query("select p from Producto p order by p.activo desc, p.ordenComanda, lower(p.nombre), p.id")
    List<Producto> findAllEnOrdenDeComanda();

    /** Where a new product goes: after every other one, active or not. */
    @Query("select coalesce(max(p.ordenComanda), 0) + 1 from Producto p")
    int nextOrdenComanda();

    /** The ingredients of a page of products, only what the cost needs: one query for the whole page. */
    @Query("""
            select new com.sanmartin.empanadas_backend.productos.internal.application.query.LineaCosto(
                       r.productoId, r.rinde, i.insumoId, i.cantidad)
            from IngredienteReceta i join i.receta r
            where r.productoId in :productoIds
            """)
    List<LineaCosto> findLineasDeCosto(@Param("productoIds") Collection<Long> productoIds);

    /** The whole aggregate in one query: detail and commands. */
    @Query("""
            select p from Producto p
            left join fetch p.receta r
            left join fetch r.ingredientes
            where p.id = :id
            """)
    Optional<Producto> findConReceta(@Param("id") Long id);
}
