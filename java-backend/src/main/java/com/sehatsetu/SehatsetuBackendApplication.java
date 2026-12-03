package com.sehatsetu;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * Entry point for the SehatSetu Healthcare Platform backend.
 * Enables Spring scheduling for automated upcoming appointment reminders.
 */
@SpringBootApplication
@EnableScheduling
public class SehatsetuBackendApplication {

	public static void main(String[] args) {
		SpringApplication.run(SehatsetuBackendApplication.class, args);
	}

}
