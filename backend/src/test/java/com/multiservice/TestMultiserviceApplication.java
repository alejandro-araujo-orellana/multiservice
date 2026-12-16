package com.multiservice;

import org.springframework.boot.SpringApplication;

public class TestMultiserviceApplication {

	public static void main(String[] args) {
		SpringApplication.from(MultiserviceApplication::main).with(TestcontainersConfiguration.class).run(args);
	}

}
