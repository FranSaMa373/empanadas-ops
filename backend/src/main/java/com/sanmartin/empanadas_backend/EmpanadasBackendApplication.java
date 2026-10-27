package com.sanmartin.empanadas_backend;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.modulith.Modulithic;

@Modulithic(systemName = "Empanadas Ops", sharedModules = "shared")
@SpringBootApplication
public class EmpanadasBackendApplication {
	public static void main(String[] args) {
		SpringApplication.run(EmpanadasBackendApplication.class, args);
	}
}