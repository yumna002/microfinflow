package com.example.money_movement_service;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;

@SpringBootTest(properties = "services.wallet.api-key=test-money-movement-wallet-api-key")
class MoneyMovementServiceApplicationTests {

	@Test
	void contextLoads() {
	}

}
