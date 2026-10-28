package com.sanmartin.empanadas_backend;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import java.util.List;
import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
@Import(TestcontainersConfiguration.class)
class EsquemaBaseTest {

    @Autowired
    JdbcTemplate jdbc;

    @Test
    void crea_las_tablas_de_r0() {
        List<String> tablas = jdbc.queryForList(
                "select table_name from information_schema.tables where table_schema = current_schema()",
                String.class
        );

        assertThat(tablas).contains("usuario", "canal", "configuracion");
    }
}