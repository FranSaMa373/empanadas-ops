package com.sanmartin.empanadas_backend.abastecimiento.internal.infrastructure.persistence;

import com.sanmartin.empanadas_backend.abastecimiento.internal.application.query.CompraResumen;
import com.sanmartin.empanadas_backend.abastecimiento.internal.domain.Compra;
import com.sanmartin.empanadas_backend.abastecimiento.internal.domain.CompraHistorica;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.Set;

public interface CompraRepository extends JpaRepository<Compra, Long> {

    /**
     * One page of the purchases list, filtered and sorted in the database: only the
     * rows of the page reach the JVM, and no item is loaded (total is stored, the
     * item count is a subquery). Every parameter is optional: null means "no filter".
     * The order comes from the {@link Pageable}'s sort (a whitelist, see {@code OrdenCompra}):
     * the query has no {@code order by} of its own.
     * Optional filters use {@code col = coalesce(:param, col)} rather than
     * {@code :param is null or ...}: in the latter Postgres sees a bare "? is null"
     * and cannot tell the parameter's type ("could not determine data type of parameter").
     *
     * <ul>
     *   <li>Replaced versions of an edited purchase never appear, whatever the filters.</li>
     *   <li>{@code anulada}: false = valid only, true = voided on purpose, null = both.</li>
     *   <li>{@code codigo}: the business number of one purchase (the user typed "CO-12");
     *       the service sends either this or {@code patron}, never both.</li>
     *   <li>{@code patron}: a lowercase LIKE pattern built by {@code PatronBusqueda.contiene}
     *       ("%queso%", with % and _ escaped by a backslash), matched against the supplier
     *       and the names of the purchase's supplies.</li>
     * </ul>
     */
    @Query(value = """
            select new com.sanmartin.empanadas_backend.abastecimiento.internal.application.query.CompraResumen(
                       c.id, c.codigo, c.fecha, c.proveedor, c.origen, c.anulada, c.totalCentavos,
                       (select cast(count(i) as int) from CompraItem i where i.compra = c))
            from Compra c
            where not exists (select 1 from Compra r where r.reemplazaA = c.id)
              and c.anulada = coalesce(:anulada, c.anulada)
              and c.fecha >= coalesce(:desde, c.fecha)
              and c.fecha <= coalesce(:hasta, c.fecha)
              and c.codigo = coalesce(:codigo, c.codigo)
              and (:patron is null
                   or lower(coalesce(c.proveedor, '')) like :patron escape '\\'
                   or exists (select 1 from CompraItem i where i.compra = c and lower(i.insumo.nombre) like :patron escape '\\'))
            """,
            countQuery = """
            select count(c)
            from Compra c
            where not exists (select 1 from Compra r where r.reemplazaA = c.id)
              and c.anulada = coalesce(:anulada, c.anulada)
              and c.fecha >= coalesce(:desde, c.fecha)
              and c.fecha <= coalesce(:hasta, c.fecha)
              and c.codigo = coalesce(:codigo, c.codigo)
              and (:patron is null
                   or lower(coalesce(c.proveedor, '')) like :patron escape '\\'
                   or exists (select 1 from CompraItem i where i.compra = c and lower(i.insumo.nombre) like :patron escape '\\'))
            """)
    Page<CompraResumen> search(@Param("anulada") Boolean anulada,
                               @Param("desde") LocalDate desde,
                               @Param("hasta") LocalDate hasta,
                               @Param("codigo") Long codigo,
                               @Param("patron") String patron,
                               Pageable pageable);

    /** One purchase with its items and their supplies, for the detail view (a single query). */
    @EntityGraph(attributePaths = {"items", "items.insumo"})
    Optional<Compra> findWithItemsById(Long id);

    /** Next business code (V8). A sequence is safe under concurrency and never hands out a code twice. */
    @Query(value = "SELECT nextval('compra_codigo_seq')", nativeQuery = true)
    long nextCodigo();

    /** SELECT ... FOR UPDATE: two simultaneous voids of the same purchase run one after the other. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select c from Compra c where c.id = :id")
    Optional<Compra> lockById(@Param("id") Long id);

    /** Whether any purchase, voided or not, has a line of this supply (its unit can no longer change). */
    @Query("select count(i) > 0 from CompraItem i where i.insumo.id = :insumoId")
    boolean existsItemByInsumoId(@Param("insumoId") Long insumoId);

    /** The same question for a whole list: the ids, among {@code insumoIds}, used by any purchase line (voided or not). */
    @Query("select distinct i.insumo.id from CompraItem i where i.insumo.id in :insumoIds")
    Set<Long> insumosConItems(@Param("insumoIds") Collection<Long> insumoIds);

    /** Valid (non-voided) purchase lines of one supply: the input of CostoVigente. */
    @Query("""
            select new com.sanmartin.empanadas_backend.abastecimiento.internal.domain.CompraHistorica(c.fecha, c.id, i.cantidad, i.costoCentavos)
            from CompraItem i join i.compra c
            where i.insumo.id = :insumoId and c.anulada = false
            """)
    List<CompraHistorica> historialValido(@Param("insumoId") Long insumoId);
}
