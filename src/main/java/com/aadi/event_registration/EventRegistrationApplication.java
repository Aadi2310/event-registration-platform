package com.aadi.event_registration;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableScheduling
public class EventRegistrationApplication {
	public static void main(String[] args) {
		SpringApplication.run(EventRegistrationApplication.class, args);
	}

}
