package dev.postula;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableScheduling
public class PostulaApplication {

	public static void main(String[] args) {
		SpringApplication.run(PostulaApplication.class, args);
	}

}
