package com.sanmartin.empanadas_backend;

import com.sanmartin.empanadas_backend.shared.idempotencia.UsuarioDelPedido;
import com.sanmartin.empanadas_backend.usuarios.UsuarioActual;
import com.sanmartin.empanadas_backend.usuarios.UsuarioActualProvider;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Bean;
import org.springframework.modulith.Modulithic;

@Modulithic(systemName = "Empanadas Ops", sharedModules = "shared")
@SpringBootApplication
public class EmpanadasBackendApplication {
	public static void main(String[] args) {
		SpringApplication.run(EmpanadasBackendApplication.class, args);
	}

	/** shared cannot depend on usuarios (usuarios depends on shared): the idempotency keys get the user here. */
	@Bean
	UsuarioDelPedido usuarioDelPedido(UsuarioActualProvider usuarioActual) {
		return () -> usuarioActual.actual().map(UsuarioActual::id);
	}
}
