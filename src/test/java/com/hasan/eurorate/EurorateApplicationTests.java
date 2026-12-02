package com.hasan.eurorate;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;

@SpringBootTest(properties = "eurorate.import.enabled=false")
class EurorateApplicationTests {

	@Test
	void contextLoads() {
	}

}
