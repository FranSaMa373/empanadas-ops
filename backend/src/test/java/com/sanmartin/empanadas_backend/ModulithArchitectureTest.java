package com.sanmartin.empanadas_backend;

import org.junit.jupiter.api.Test;
import org.springframework.modulith.core.ApplicationModules;

class ModulithArchitectureTest {

    private static final ApplicationModules MODULES =
            ApplicationModules.of(EmpanadasBackendApplication.class);

    @Test
    void los_modulos_respetan_sus_fronteras() {
        MODULES.verify();
    }
}
