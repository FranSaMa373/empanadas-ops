package com.sanmartin.empanadas_backend;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class OpenApiDocsTest {

    @Autowired
    MockMvc mvc;

    @Test
    void api_docs_es_publico_y_documenta_los_endpoints() throws Exception {
        mvc.perform(get("/v3/api-docs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.info.title").value("Empanadas Ops API"))
                .andExpect(jsonPath("$.paths['/api/me']").exists())
                .andExpect(jsonPath("$.paths['/api/auth/csrf']").exists())
                .andExpect(jsonPath("$.paths['/api/me/nombre']").exists())
                .andExpect(jsonPath("$.paths['/api/me/password']").exists())
                .andExpect(jsonPath("$.paths['/api/usuarios']").exists());
    }

    @Test
    void los_dtos_de_sesion_marcan_todos_los_campos_como_requeridos() throws Exception {
        // De esto depende que openapi-typescript genere campos sin `?`.
        mvc.perform(get("/v3/api-docs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.components.schemas.MeResponse.required",
                        containsInAnyOrder("id", "nombre", "email", "rol")))
                .andExpect(jsonPath("$.components.schemas.UsuarioResponse.required",
                        containsInAnyOrder("id", "email", "nombre", "rol", "activo", "version")))
                .andExpect(jsonPath("$.components.schemas.CsrfResponse.required",
                        containsInAnyOrder("token", "headerName")));
    }

    @Test
    void swagger_ui_es_publico() throws Exception {
        mvc.perform(get("/swagger-ui/index.html"))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(MediaType.TEXT_HTML));
        // The prod profile turns these off (PerfilProdTest); without a profile they stay.
        mvc.perform(get("/webjars/swagger-ui/index.html"))
                .andExpect(status().isOk());
    }
}