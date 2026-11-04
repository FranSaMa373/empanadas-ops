package com.sanmartin.empanadas_backend.productos.internal.web;

import com.sanmartin.empanadas_backend.productos.internal.application.ProductosService;
import com.sanmartin.empanadas_backend.productos.internal.application.command.DefinirReceta;
import com.sanmartin.empanadas_backend.productos.internal.application.query.EstadoProducto;
import com.sanmartin.empanadas_backend.productos.internal.application.query.ProductoDetalle;
import com.sanmartin.empanadas_backend.productos.internal.application.query.ProductoResumen;
import com.sanmartin.empanadas_backend.shared.persistence.Pagina;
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

    /** GET /api/productos?texto=&estado=ACTIVOS|INACTIVOS|TODOS&pagina=&tamanio= (unknown estado = 400). */
    @GetMapping
    public Pagina<ProductoResumen> listar(@RequestParam(required = false) String texto,
                                          @RequestParam(required = false) EstadoProducto estado,
                                          @RequestParam(required = false) Integer pagina,
                                          @RequestParam(required = false) Integer tamanio) {
        return service.listProductos(texto, estado,
                pagina == null ? 0 : pagina,
                tamanio == null ? ProductosService.TAMANIO_PAGINA : tamanio);
    }

    @GetMapping("/{id}")
    public ProductoDetalle detalle(@PathVariable Long id) {
        return service.getProducto(id);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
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
    public void desactivar(@PathVariable Long id) {
        service.desactivarProducto(id);
    }

    @PostMapping("/{id}/reactivar")
    @ResponseStatus(HttpStatus.NO_CONTENT)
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
