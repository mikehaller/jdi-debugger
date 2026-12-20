package com.smartwerkz.debugger.model;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

/**
 * Unit tests for entity value semantics: DBase implements equals/hashCode/
 * toString via reflection, and DStep offers a compact print form.
 */
public class ModelTest {

	private static DStep step(String declaringType, String methodName,
			int lineNumber) {
		DStep step = new DStep();
		step.setDeclaringType(declaringType);
		step.setMethodName(methodName);
		step.setLineNumber(lineNumber);
		step.setStackFrameDepth(1);
		return step;
	}

	@Test
	public void printShortLineFormatsTypeMethodLine() {
		// Note: DStep.printShortLine() separates the line number with a dot,
		// unlike PrintUtils.printSteps() which uses a colon.
		assertEquals("example.Foo.doSomething.42",
				step("example.Foo", "doSomething", 42).printShortLine());
	}

	@Test
	public void equalStepsAreEqual() {
		DStep a = step("example.Foo", "doSomething", 42);
		DStep b = step("example.Foo", "doSomething", 42);
		assertEquals(a, b);
		assertEquals(a.hashCode(), b.hashCode());
	}

	@Test
	public void differentStepsAreNotEqual() {
		DStep a = step("example.Foo", "doSomething", 42);
		DStep b = step("example.Foo", "doSomething", 43);
		assertNotEquals(a, b);
		assertFalse(a.equals(step("example.Bar", "doSomething", 42)));
	}

	@Test
	public void idIsPartOfIdentity() {
		// Reflection-based equals compares the id field too: a persisted
		// step with id=1 differs from an identical-but-unsaved one.
		DStep a = step("example.Foo", "doSomething", 42);
		DStep b = step("example.Foo", "doSomething", 42);
		b.setId(1L);
		assertNotEquals(a, b);
	}

	@Test
	public void toStringMentionsFields() {
		DStep s = step("example.Foo", "doSomething", 42);
		String text = s.toString();
		assertTrue("toString should mention the declaring type",
				text.contains("example.Foo"));
		assertTrue("toString should mention the method name",
				text.contains("doSomething"));
	}

}