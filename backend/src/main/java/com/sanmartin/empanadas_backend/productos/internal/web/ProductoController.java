package com.sanmartin.empanadas_backend.productos.internal.web;

import com.sanmartin.empanadas_backend.productos.internal.application.ProductosService;
import com.sanmartin.empanadas_backend.productos.internal.application.command.DefinirReceta;
import com.sanmartin.empanadas_backend.productos.internal.application.query.EstadoProducto;
import com.sanmartin.empanadas_backend.productos.internal.application.query.OrdenProducto;
import com.sanmartin.empanadas_backend.productos.internal.application.query.ProductoDetalle;
import com.sanmartin.empanadas_backend.productos.internal.application.query.ProductoResumen;
import com.sanmartin.empanadas_backend.shared.idempotencia.Idempotente;
import com.sanmartin.empanadas_backend.shared.persistence.Pagina;
import io.swagger.v3.oas.annotations.Parameter;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/productos")
@RequiredArgsConstructor
public class ProductoController {

    private final ProductosService service;

    /**
     * GET /api/productos?texto=&estado=ACTIVOS|INACTIVOS|TODOS&orden=nombre,asc|nombre,desc&pagina=&tamanio=
     * Unknown estado or orden = 400. Only the name sorts: the cost is computed on read.
     */
    @GetMapping
    public Pagina<ProductoResumen> listar(@RequestParam(required = false) String texto,
                                          @RequestParam(required = false) EstadoProducto estado,
                                          @Parameter(description = "nombre,asc (default) or nombre,desc",
                                                  example = "nombre,asc")
                                          @RequestParam(required = false) String orden,
                                          @RequestParam(required = false) Integer pagina,
                                          @RequestParam(required = false) Integer tamanio) {
        return service.listProductos(texto, estado, OrdenProducto.parse(orden),
                pagina == null ? 0 : pagina,
                tamanio == null ? ProductosService.TAMANIO_PAGINA : tamanio);
    }

    @GetMapping("/{id}")
    public ProductoDetalle detalle(@PathVariable Long id) {
        return service.getProducto(id);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Idempotente
    public ProductoDetalle crear(@Valid @RequestBody CrearProductoRequest request) {
        return service.crearProducto(request.nombre());
    }

    @PutMapping("/{id}")
    public ProductoDetalle renombrar(@PathVariable Long id, @Valid @RequestBody RenombrarProductoRequest request) {
        return service.renameProducto(id, request.nombre(), request.version());
    }

    /** Soft delete: kept with its recipe, hidden from the list unless asked for. */
    @PostMapping("/{id}/desactivar")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Idempotente
    public void desactivar(@PathVariable Long id) {
        service.desactivarProducto(id);
    }

    @PostMapping("/{id}/reactivar")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Idempotente
    public void reactivar(@PathVariable Long id) {
        service.reactivarProducto(id);
    }

    /** Creates or replaces the recipe (the body is the whole recipe, not a patch). */
    @PutMapping("/{id}/receta")
    public ProductoDetalle definirReceta(@PathVariable Long id, @Valid @RequestBody DefinirReceta request) {
        return service.defineReceta(id, request);
    }

    /** Returns the product without recipe, with its new version. */
    @DeleteMapping("/{id}/receta")
    public ProductoDetalle quitarReceta(@PathVariable Long id, @RequestParam @NotNull Long version) {
        return service.removeReceta(id, version);
    }
}
