package com.sanmartin.empanadas_backend.usuarios;

import java.util.Map;
import java.util.Set;

/** Public read port: other modules show who did something through this contract, never the entity. */
public interface NombresUsuarios {

    /** Batch lookup by id. Unknown ids are absent from the result; inactive users are included. */
    Map<Long, String> nombresDe(Set<Long> ids);
}
