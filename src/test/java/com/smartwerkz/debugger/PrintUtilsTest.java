package com.smartwerkz.debugger;

import static org.junit.Assert.assertEquals;

import java.util.ArrayList;
import java.util.List;

import org.junit.Test;

import com.smartwerkz.debugger.model.DStep;

public class PrintUtilsTest {
	
	@Test
	public void testPrintRun() throws Exception {
		List<DStep> steps = new ArrayList<DStep>();

		DStep step0 = new DStep();
		step0.setDeclaringType("example.Foo");
		step0.setMethodName("doSomething");
		step0.setLineNumber(1);
		step0.setStackFrameDepth(1);
		steps.add(step0);

		DStep step1 = new DStep();
		step1.setDeclaringType("example.Foo");
		step1.setMethodName("anotherMethod");
		step1.setLineNumber(1);
		step1.setStackFrameDepth(2);
		steps.add(step1);

		StringBuffer sb = new StringBuffer();
		sb.append("example.Foo.doSomething:1\n");
		sb.append(" example.Foo.anotherMethod:1\n");

		assertEquals(sb.toString(), PrintUtils.printSteps(steps));

	}

	@Test
	public void testPrintRunCodeIndicesHidden() throws Exception {
		List<DStep> steps = new ArrayList<DStep>();

		DStep step0 = new DStep();
		step0.setDeclaringType("example.Foo");
		step0.setMethodName("doSomething");
		step0.setLineNumber(1);
		step0.setCodeIndex(1L);
		step0.setStackFrameDepth(1);
		steps.add(step0);

		DStep step1 = new DStep();
		step1.setDeclaringType("example.Foo");
		step1.setMethodName("doSomething");
		step1.setLineNumber(1);
		step1.setCodeIndex(2L);
		step1.setStackFrameDepth(1);
		steps.add(step1);

		DStep step2 = new DStep();
		step2.setDeclaringType("example.Foo");
		step2.setMethodName("anotherMethod");
		step2.setLineNumber(1);
		step2.setStackFrameDepth(2);
		steps.add(step2);

		StringBuffer sb = new StringBuffer();
		sb.append("example.Foo.doSomething:1\n");
		sb.append(" example.Foo.anotherMethod:1\n");

		assertEquals(sb.toString(), PrintUtils.printSteps(steps));

	}

	@Test
	public void printEmptyStepList() throws Exception {
		assertEquals("", PrintUtils.printSteps(new ArrayList<DStep>()));
	}

	@Test
	public void printCollapsesConsecutiveDuplicatesOnSameLine() throws Exception {
		// Multiple statements on one line produce several step events;
		// only the first should be printed.
		List<DStep> steps = new ArrayList<DStep>();
		for (int i = 0; i < 3; i++) {
			DStep step = new DStep();
			step.setDeclaringType("example.Foo");
			step.setMethodName("doSomething");
			step.setLineNumber(7);
			step.setStackFrameDepth(1);
			steps.add(step);
		}
		assertEquals("example.Foo.doSomething:7\n",
				PrintUtils.printSteps(steps));
	}

	@Test
	public void printIndentsByStackFrameDepth() throws Exception {
		List<DStep> steps = new ArrayList<DStep>();
		DStep outer = new DStep();
		outer.setDeclaringType("example.Foo");
		outer.setMethodName("outer");
		outer.setLineNumber(1);
		outer.setStackFrameDepth(1);
		steps.add(outer);
		DStep inner = new DStep();
		inner.setDeclaringType("example.Foo");
		inner.setMethodName("inner");
		inner.setLineNumber(2);
		inner.setStackFrameDepth(3);
		steps.add(inner);

		assertEquals("example.Foo.outer:1\n"
				+ "  example.Foo.inner:2\n", PrintUtils.printSteps(steps));
	}

}
