package br.edu.ufam.chamada_api;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import br.edu.ufam.chamada_api.infra.SeedProperties;
import org.springframework.scheduling.annotation.EnableScheduling;
@SpringBootApplication
@EnableScheduling
@EnableConfigurationProperties(SeedProperties.class)
public class ChamadaApiApplication {

	public static void main(String[] args) {
		SpringApplication.run(ChamadaApiApplication.class, args);
	}

}
