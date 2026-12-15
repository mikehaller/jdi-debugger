package com.smartwerkz.debugger;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;

import java.util.HashSet;
import java.util.Set;

import org.junit.After;
import org.junit.Before;
import org.junit.Ignore;
import org.junit.Test;
import org.springframework.context.support.ClassPathXmlApplicationContext;

import com.smartwerkz.debugger.dao.BaseDao;
import com.smartwerkz.debugger.model.DClassLoader;
import com.smartwerkz.debugger.model.DRun;
import com.smartwerkz.debugger.model.DRunArgument;
import com.smartwerkz.debugger.model.DStep;

@Ignore("Spring config SpringApplicationContext-Unittesting.xml is missing from the archived source, so setup() cannot load a context. Kept for the archive; compilation errors fixed.")
public class PersistenceTest {

	private ClassPathXmlApplicationContext ctx;
	private BaseDao dao;

	@Before
	public void setup() {
		System.out.println("setup");
		ctx = new ClassPathXmlApplicationContext(
				new String[] { "SpringApplicationContext-Unittesting.xml" });
		dao = (BaseDao) ctx.getBean("debuggerDao");
	}

	@After
	public void shutdown() {
		ctx = null;
		dao = null;
		/*
		 * Make sure DB is completely wiped before next testmethod is started
		 */
		org.hsqldb.DatabaseManager.closeDatabases(0);
	}

	@Test
	public void storeSteps() throws Exception {
		DStep step = new DStep();
		assertEquals(0, dao.count(DStep.class));
		dao.save(step);
		assertEquals(1, dao.count(DStep.class));
		dao.save(new DStep());
		assertEquals(2, dao.count(DStep.class));
	}

	@Test
	public void storeStepWithRun() throws Exception {
		assertEquals(0, dao.count(DRun.class));
		assertEquals(0, dao.count(DStep.class));

		DRun run = new DRun();
		dao.save(run);
		DStep step = new DStep();
		step.setRun(run);
		dao.save(step);

		assertEquals(1, dao.count(DStep.class));
		assertEquals(1, dao.count(DRun.class));
	}

	@Test
	public void testRun() throws Exception {
		DRun run = new DRun();
		run.setAbsoluteStartTimestamp(new Long(123L));
		assertEquals(0, dao.count(DRun.class));

		dao.save(run);

		assertEquals(1, dao.count(DRun.class));
		DRun find = dao.find(DRun.class, 1L);
		assertEquals(123L, find.getAbsoluteStartTimestamp().longValue());
	}

	@Test
	public void testRunWithArguments() throws Exception {
		assertEquals(0, dao.count(DRun.class));

		DRun run = new DRun();

		Set<DRunArgument> arguments = new HashSet<DRunArgument>();
		DRunArgument runArgument = new DRunArgument();
		runArgument.setKey("foo");
		runArgument.setValue("bar");
		runArgument.setDRun(run);
		arguments.add(runArgument);
		run.setArguments(arguments);

		dao.save(run);

		assertEquals(1, dao.count(DRun.class));
		DRun found = dao.find(DRun.class, 1L);
		assertNotNull(found);
		assertNotNull(found.getArguments());
		DRunArgument next = found.getArguments().iterator().next();
		assertNotNull(next.getId());
		assertEquals("foo", next.getKey());
		assertEquals("bar", next.getValue());
	}

	@Test
	public void testClassLoader() throws Exception {
		DClassLoader cl = new DClassLoader();
		assertEquals(0, dao.count(DClassLoader.class));
		dao.save(cl);
		assertEquals(1, dao.count(DClassLoader.class));
	}

	@Test
	public void testFindLatest() throws Exception {
		assertEquals(0, dao.count(DClassLoader.class));
		DClassLoader cl1 = new DClassLoader();
		cl1.setInstanceId("foo");
		DClassLoader cl2 = new DClassLoader();
		cl2.setInstanceId("bar");
		dao.save(cl1);
		dao.save(cl2);
		assertEquals(2, dao.count(DClassLoader.class));
		DClassLoader found = dao.findLatest(DClassLoader.class);
		assertEquals(cl2, found);
		assertEquals("bar", found.getInstanceId());
	}

	@Test
	public void testFindPrevious() throws Exception {
		assertEquals(0, dao.count(DClassLoader.class));
		DClassLoader cl1 = new DClassLoader();
		cl1.setInstanceId("foo");
		DClassLoader cl2 = new DClassLoader();
		cl2.setInstanceId("bar");
		dao.save(cl1);
		dao.save(cl2);
		assertEquals(2, dao.count(DClassLoader.class));
		DClassLoader latest = dao.findLatest(DClassLoader.class);
		assertEquals(cl2, latest);
		assertEquals("bar", latest.getInstanceId());
		DClassLoader previous = dao.findPrevious(DClassLoader.class,latest.getId());
		assertEquals(cl1, previous);
		assertEquals("foo", previous.getInstanceId());
	}
	
	@Test
	public void testFindNext() throws Exception {
		assertEquals(0, dao.count(DClassLoader.class));
		DClassLoader cl1 = new DClassLoader();
		cl1.setInstanceId("foo");
		DClassLoader cl2 = new DClassLoader();
		cl2.setInstanceId("bar");
		dao.save(cl1);
		dao.save(cl2);
		assertEquals(2, dao.count(DClassLoader.class));
		DClassLoader next = dao.findNext(DClassLoader.class,cl1.getId());
		assertEquals(cl2, next);
		assertEquals("bar", next.getInstanceId());
	}
	
	@Test
	public void testFindFirst() throws Exception {
		assertEquals(0, dao.count(DClassLoader.class));
		DClassLoader cl1 = new DClassLoader();
		cl1.setInstanceId("foo");
		DClassLoader cl2 = new DClassLoader();
		cl2.setInstanceId("bar");
		dao.save(cl1);
		dao.save(cl2);
		assertEquals(2, dao.count(DClassLoader.class));
		DClassLoader next = dao.findFirst(DClassLoader.class);
		assertEquals(cl1, next);
		assertEquals("foo", next.getInstanceId());
	}

}
