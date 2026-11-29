package dev.postula;

import org.springframework.boot.SpringApplication;

public class TestPostulaApplication {

	public static void main(String[] args) {
		SpringApplication.from(PostulaApplication::main).with(TestcontainersConfiguration.class).run(args);
	}

}
