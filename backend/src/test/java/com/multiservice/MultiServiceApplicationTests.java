package com.multiservice;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;

/**
 * Boots the full application against a real PostGIS container: Flyway applies every migration
 * to a fresh database, then Hibernate validates the entities against the resulting schema.
 */
@Import(TestcontainersConfiguration.class)
@SpringBootTest
class MultiServiceApplicationTests {

	@Test
	void contextLoads() {
	}

}
