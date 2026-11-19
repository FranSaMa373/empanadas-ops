package com.sanmartin.empanadas_backend.productos;

import java.util.Map;
import java.util.Optional;
import java.util.Set;

/** Public read port: other modules ask for products and recipes through this contract, never the entities. */
public interface RecetasProductos {

    /** Inactive products are included; empty when the id does not exist. */
    Optional<ProductoConReceta> productoDe(Long id);

    /** Batch lookup of names by id. Unknown ids are absent from the result. */
    Map<Long, String> nombresDe(Set<Long> ids);
}
