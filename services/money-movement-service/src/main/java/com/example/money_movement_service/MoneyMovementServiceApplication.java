package com.example.money_movement_service;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;



@SpringBootApplication(
	scanBasePackages = {
		"com.example.money_movement_service",
		"com.example.money_movement_service.modules.transaction",
		"com.example.money_movement_service.modules.payment.provider"
	}
)
public class MoneyMovementServiceApplication {

	public static void main(String[] args) {
		SpringApplication.run(MoneyMovementServiceApplication.class, args);
	}

}
