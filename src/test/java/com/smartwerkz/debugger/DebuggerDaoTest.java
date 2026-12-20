package com.smartwerkz.debugger;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.util.Collection;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.springframework.context.support.ClassPathXmlApplicationContext;

import com.smartwerkz.debugger.dao.DebuggerDao;
import com.smartwerkz.debugger.model.DRun;
import com.smartwerkz.debugger.model.DStep;
import com.smartwerkz.debugger.model.DVariable;

/**
 * Unit tests for {@link DebuggerDao#findVariablesForStep(Long)} - the query
 * behind "what were the variables at step N?" replay.
 */
public class DebuggerDaoTest {

	private ClassPathXmlApplicationContext ctx;

	private DebuggerDao dao;

	@Before
	public void setup() {
		ctx = new ClassPathXmlApplicationContext(
				new String[] { "SpringApplicationContext-Unittesting.xml" });
		dao = (DebuggerDao) ctx.getBean("debuggerDao");
	}

	@After
	public void shutdown() {
		if (ctx != null) {
			ctx.close();
		}
		/*
		 * Make sure DB is completely wiped before next testmethod is started
		 */
		org.hsqldb.DatabaseManager.closeDatabases(0);
	}

	@Test
	public void findVariablesForStepReturnsOnlyThatStepsVariables() {
		DRun run = new DRun();
		dao.save(run);

		DStep step1 = new DStep();
		step1.setRun(run);
		dao.save(step1);

		DStep step2 = new DStep();
		step2.setRun(run);
		dao.save(step2);

		DVariable x1 = new DVariable();
		x1.setRun(run);
		x1.setStep(step1);
		x1.setName("x");
		x1.setValue("1");
		x1.setTypeName("int");
		dao.save(x1);

		DVariable x2 = new DVariable();
		x2.setRun(run);
		x2.setStep(step1);
		x2.setName("x");
		x2.setValue("2");
		x2.setTypeName("int");
		dao.save(x2);

		DVariable foo = new DVariable();
		foo.setRun(run);
		foo.setStep(step2);
		foo.setName("foo");
		foo.setValue("bar");
		foo.setTypeName("String");
		dao.save(foo);

		Collection<DVariable> step1Variables = dao
				.findVariablesForStep(step1.getId());
		assertEquals(2, step1Variables.size());
		for (DVariable variable : step1Variables) {
			assertEquals("x", variable.getName());
			assertTrue("1".equals(variable.getValue())
					|| "2".equals(variable.getValue()));
		}

		Collection<DVariable> step2Variables = dao
				.findVariablesForStep(step2.getId());
		assertEquals(1, step2Variables.size());
		assertEquals("foo", step2Variables.iterator().next().getName());
	}

	@Test
	public void findVariablesForStepWithoutVariablesIsEmpty() {
		DRun run = new DRun();
		dao.save(run);
		DStep step = new DStep();
		step.setRun(run);
		dao.save(step);

		Collection<DVariable> variables = dao
				.findVariablesForStep(step.getId());
		assertTrue(variables.isEmpty());
	}

}