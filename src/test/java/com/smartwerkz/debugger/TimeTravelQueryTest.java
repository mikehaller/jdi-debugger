package com.smartwerkz.debugger;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;

import java.io.File;
import java.util.Map;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.springframework.context.support.ClassPathXmlApplicationContext;

import com.smartwerkz.debugger.dao.BaseDao;
import com.smartwerkz.debugger.model.DRun;
import com.smartwerkz.debugger.model.DStep;
import com.smartwerkz.debugger.model.DVariable;
import com.smartwerkz.debugger.query.TimeTravelQuery;
import com.sun.jdi.Bootstrap;
import com.sun.jdi.VirtualMachine;
import com.sun.jdi.VirtualMachineManager;
import com.sun.jdi.connect.Connector;
import com.sun.jdi.connect.Connector.Argument;
import com.sun.jdi.connect.LaunchingConnector;

/**
 * Formalizes the canonical time-travel questions against a recorded
 * {@code TestMain} session, using the plain-JPA {@link TimeTravelQuery} API:
 *
 * <ul>
 * <li>"At the moment doAnotherThing ran with i == 2, what was x?" -&gt; 2
 * (from the caller frame recorded on the same step, issue #6)</li>
 * <li>"Was foo initialized at that moment?" -&gt; no, it is not visible yet;
 * it first appears on the step after its assignment</li>
 * </ul>
 */
public class TimeTravelQueryTest {

	private static final long TEST_TIMEOUT_MS = 60_000;

	private static final String DEBUGGEE_MAIN_CLASS = "com.smartwerkz.debuggee.TestMain";

	private ClassPathXmlApplicationContext ctx;

	private Debugger debugger;

	private BaseDao dao;

	private TimeTravelQuery query;

	@Before
	public void setup() {
		ctx = new ClassPathXmlApplicationContext(
				new String[] { "SpringApplicationContext-Development.xml" });
		debugger = (Debugger) ctx.getBean("debugger");
		dao = (BaseDao) ctx.getBean("debuggerDao");
		query = (TimeTravelQuery) ctx.getBean("timeTravelQuery");
	}

	@After
	public void shutdown() {
		if (ctx != null) {
			ctx.close();
		}
	}

	@Test(timeout = TEST_TIMEOUT_MS)
	public void testCanonicalTimeTravelQuestions() throws Exception {
		LaunchingConnector connector = getLaunchingConnector();
		Map<String, Argument> arguments = connector.defaultArguments();
		arguments.get("main").setValue(DEBUGGEE_MAIN_CLASS);
		arguments.get("options").setValue(
				"-cp " + new File("target/classes").getAbsolutePath());
		VirtualMachine launch = connector.launch(arguments);
		Long runId = debugger.recordSession(launch, arguments);
		assertNotNull(runId);

		// Question 1: at the moment doAnotherThing ran with i == 2, what
		// was x? The loop variable x lives in the caller frame; thanks to
		// full-frame recording it is on the moment's own step record.
		DStep moment = query.findMoment(runId, "doAnotherThing", "i", "2");
		assertNotNull("expected a doAnotherThing step with i == 2", moment);
		assertEquals("doAnotherThing", moment.getMethodName());

		DVariable x = query.resolveVariableAtMoment(runId, "doAnotherThing",
				"i", "2", "x");
		assertNotNull("x must be resolvable at the moment", x);
		assertEquals("2", x.getValue());
		assertEquals("x must come from the caller frame", Integer.valueOf(1),
				x.getFrameDepth());

		// Question 2: was foo initialized at that moment? foo is declared
		// later in main(), so it must NOT be visible yet.
		DVariable fooAtMoment = query.resolveVariableAtMoment(runId,
				"doAnotherThing", "i", "2", "foo");
		assertNull("foo must not be visible before its assignment",
				fooAtMoment);

		// ... and when DOES foo first become visible? On a main() step,
		// after the assignment line, with value "bar".
		DStep fooFirst = query.findFirstStepWithVariable(runId, "foo");
		assertNotNull("foo must become visible at some point", fooFirst);
		assertEquals("main", fooFirst.getMethodName());
		DVariable foo = query.findNearestVisibleVariable(runId,
				fooFirst.getId(), "foo");
		assertNotNull(foo);
		// JDI's Value.toString() renders Strings with quotes.
		assertEquals("\"bar\"", foo.getValue());

		// Sanity: the session really recorded steps.
		DRun run = debugger.getRun(runId);
		assertNotNull(run);
		assertEquals(1, dao.findAll(DRun.class).size());
	}

	private LaunchingConnector getLaunchingConnector() {
		VirtualMachineManager vmm = Bootstrap.virtualMachineManager();
		for (Connector connector : vmm.allConnectors()) {
			if ("com.sun.jdi.CommandLineLaunch".equals(connector.name())) {
				return (LaunchingConnector) connector;
			}
		}
		throw new IllegalStateException("No CommandLineLaunch connector");
	}

}