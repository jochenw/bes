package com.github.jochenw.bes.core.api;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class BesCoreTest {
	private BesCore besCore;

	@BeforeAll
	static void init() {
		BesCore.getInstance().init((b) -> {
			
		}, "bes-test.properties");
	}

	@Test
	void test() {
	}

}
