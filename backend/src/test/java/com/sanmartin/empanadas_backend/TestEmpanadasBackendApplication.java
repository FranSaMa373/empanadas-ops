package com.sanmartin.empanadas_backend;

import org.springframework.boot.SpringApplication;

public class TestEmpanadasBackendApplication {

	public static void main(String[] args) {
		SpringApplication.from(EmpanadasBackendApplication::main).with(TestcontainersConfiguration.class).run(args);
	}

}
