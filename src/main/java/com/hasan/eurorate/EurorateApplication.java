package com.hasan.eurorate;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

@SpringBootApplication
@ConfigurationPropertiesScan
public class EurorateApplication {

	public static void main(String[] args) {
		SpringApplication.run(EurorateApplication.class, args);
	}

}
