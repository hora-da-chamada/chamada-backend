package br.edu.ufam.chamada_api;

import org.junit.jupiter.api.Disabled;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;

@Disabled("Precisa de banco e JWT_SECRET. Reativar quando houver perfil de teste (H2 ou Testcontainers).")
@SpringBootTest
class ChamadaApiApplicationTests {

	@Test
	void contextLoads() {
	}

}