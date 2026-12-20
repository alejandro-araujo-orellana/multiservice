package com.multiservice;

import org.junit.jupiter.api.Test;
import org.springframework.modulith.core.ApplicationModules;

/** Fails the build if any module reaches into another module's internal packages. */
class ModularityTest {

	static final ApplicationModules MODULES = ApplicationModules.of(MultiServiceApplication.class);

	@Test
	void modulesRespectBoundaries() {
		MODULES.verify();
	}

}
