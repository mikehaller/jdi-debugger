package com.smartwerkz.debugger;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.Map;

import org.junit.Test;

import com.smartwerkz.debugger.model.DRun;
import com.smartwerkz.debugger.model.DRunArgument;
import com.sun.jdi.connect.Connector.Argument;

/**
 * Unit tests for {@link ConverterUtils}: JDI launch arguments <-> entities.
 */
public class ConverterUtilsTest {

	/**
	 * Minimal stand-in for a JDI {@link Argument} - the converter only ever
	 * calls value().
	 */
	private static class FakeArgument implements Argument {

		private final String value;

		FakeArgument(String value) {
			this.value = value;
		}

		@Override
		public String name() {
			return "fake";
		}

		@Override
		public String label() {
			return "Fake";
		}

		@Override
		public String description() {
			return "Fake argument for unit tests";
		}

		@Override
		public String value() {
			return value;
		}

		@Override
		public void setValue(String value) {
			throw new UnsupportedOperationException();
		}

		@Override
		public boolean isValid(String value) {
			return true;
		}

		@Override
		public boolean mustSpecify() {
			return false;
		}
	}

	@Test
	public void convertToArgumentsStoresKeyValuePairs() {
		Map<String, Argument> arguments = new LinkedHashMap<String, Argument>();
		arguments.put("main", new FakeArgument("com.example.Main"));
		arguments.put("options", new FakeArgument("-cp /tmp/classes"));

		DRun run = new DRun();
		Collection<DRunArgument> converted = ConverterUtils
				.convertToArguments(run, arguments);

		assertEquals(2, converted.size());
		for (DRunArgument argument : converted) {
			if ("main".equals(argument.getKey())) {
				assertEquals("com.example.Main", argument.getValue());
			} else {
				assertEquals("options", argument.getKey());
				assertEquals("-cp /tmp/classes", argument.getValue());
			}
			assertEquals(run, argument.getDRun());
		}
	}

	@Test
	public void convertToArgumentsHandlesNull() {
		DRun run = new DRun();
		Collection<DRunArgument> converted = ConverterUtils
				.convertToArguments(run, null);
		assertTrue(converted.isEmpty());
	}

	@Test
	public void convertToArgumentsHandlesEmptyMap() {
		DRun run = new DRun();
		Collection<DRunArgument> converted = ConverterUtils.convertToArguments(
				run, new LinkedHashMap<String, Argument>());
		assertTrue(converted.isEmpty());
	}

	@Test
	public void convertToStringsExtractsValues() {
		Map<String, Argument> arguments = new LinkedHashMap<String, Argument>();
		arguments.put("main", new FakeArgument("com.example.Main"));
		arguments.put("options", new FakeArgument("-cp /tmp/classes"));

		Map<String, String> converted = ConverterUtils
				.convertToStrings(arguments);

		assertEquals(2, converted.size());
		assertEquals("com.example.Main", converted.get("main"));
		assertEquals("-cp /tmp/classes", converted.get("options"));
	}

	@Test
	public void convertToStringsHandlesNull() {
		assertNull(ConverterUtils.convertToStrings(null));
	}

}