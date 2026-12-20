package com.multiservice;

import org.springframework.boot.SpringApplication;

/** Runs the app locally with a Testcontainers PostGIS instead of Docker Compose. */
public class TestMultiServiceApplication {

	public static void main(String[] args) {
		SpringApplication.from(MultiServiceApplication::main).with(TestcontainersConfiguration.class).run(args);
	}

}
