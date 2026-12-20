package com.smartwerkz.debugger;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.util.List;
import java.util.Map;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.springframework.context.support.ClassPathXmlApplicationContext;

import com.smartwerkz.debugger.dao.BaseDao;
import com.smartwerkz.debugger.model.DStep;
import com.sun.jdi.Bootstrap;
import com.sun.jdi.VirtualMachine;
import com.sun.jdi.VirtualMachineManager;
import com.sun.jdi.connect.Connector;
import com.sun.jdi.connect.LaunchingConnector;
import com.sun.jdi.connect.Connector.Argument;

/**
 * Headless, non-interactive tests for the debugger's advanced event capture:
 * breakpoints, watchpoints, exceptions and monitor contention.
 *
 * Everything is event-driven and automated: breakpoints/watchpoints are
 * configured BEFORE recording, the event loop resumes the target on its own
 * (no user input possible or needed), and the test ends when the debuggee
 * exits. A JUnit timeout guarantees the test can never hang the build.
 */
public class AdvancedFeaturesTest {

	private static final long TEST_TIMEOUT_MS = 60_000;

	private static final String DEBUGGEE_MAIN_CLASS = "com.smartwerkz.debuggee.AdvancedTestMain";

	private ClassPathXmlApplicationContext ctx;

	private Debugger debugger;

	private BaseDao dao;

	@Before
	public void setup() {
		ctx = new ClassPathXmlApplicationContext(
				new String[] { "SpringApplicationContext-Development.xml" });
		debugger = (Debugger) ctx.getBean("debugger");
		dao = (BaseDao) ctx.getBean("debuggerDao");
	}

	@After
	public void shutdown() {
		if (ctx != null) {
			ctx.close();
		}
	}

	@Test(timeout = TEST_TIMEOUT_MS)
	public void testBreakpointIsRecordedAndSessionResumesAutomatically()
			throws Exception {
		debugger.addBreakpoint(DEBUGGEE_MAIN_CLASS, "breakpointTarget");
		Long runId = recordDebuggee();
		assertNotNull(runId);

		DStep breakpoint = findStepByEventType("BREAKPOINT");
		assertNotNull("breakpoint hit must be recorded", breakpoint);
		assertEquals("breakpointTarget", breakpoint.getMethodName());
		assertEquals(DEBUGGEE_MAIN_CLASS, breakpoint.getDeclaringType());
	}

	@Test(timeout = TEST_TIMEOUT_MS)
	public void testWatchpointIsRecorded() throws Exception {
		debugger.addWatchpoint(DEBUGGEE_MAIN_CLASS, "watchedField");
		Long runId = recordDebuggee();
		assertNotNull(runId);

		DStep watchpoint = findStepByEventType("WATCHPOINT");
		assertNotNull("watchpoint hit must be recorded", watchpoint);
		assertTrue("note should mention the watched field: "
				+ watchpoint.getNote(),
				watchpoint.getNote().contains("watchedField"));
	}

	@Test(timeout = TEST_TIMEOUT_MS)
	public void testThrownExceptionIsRecorded() throws Exception {
		Long runId = recordDebuggee();
		assertNotNull(runId);

		DStep exception = findStepByEventType("EXCEPTION");
		assertNotNull("thrown exception must be recorded", exception);
		assertTrue("note should carry the exception type: "
				+ exception.getNote(),
				exception.getNote().contains("IllegalStateException"));
	}

	@Test(timeout = TEST_TIMEOUT_MS)
	public void testMonitorContentionIsRecorded() throws Exception {
		Long runId = recordDebuggee();
		assertNotNull(runId);

		DStep contention = findStepByEventType("MONITOR_CONTENDED");
		assertNotNull("monitor contention must be recorded", contention);
		assertTrue("note should name the contending thread: "
				+ contention.getNote(),
			contention.getNote().contains("contender"));
	}

	/**
	 * Launch the debuggee, record the full session, return the run id.
	 * Blocks only until the debuggee exits on its own.
	 */
	private Long recordDebuggee() throws Exception {
		VirtualMachineManager vmm = Bootstrap.virtualMachineManager();
		LaunchingConnector launchingConnector = null;
		for (Connector connector : vmm.allConnectors()) {
			if ("com.sun.jdi.CommandLineLaunch".equals(connector.name())) {
				launchingConnector = (LaunchingConnector) connector;
			}
		}
		assertNotNull("Could not find Launching Connector",
				launchingConnector);
		final Map<String, Argument> arguments = launchingConnector
				.defaultArguments();
		arguments.get("main").setValue(DEBUGGEE_MAIN_CLASS);
		arguments.get("options").setValue(
				"-cp " + new File("target/classes").getAbsolutePath());
		final VirtualMachine launch = launchingConnector.launch(arguments);
		return debugger.recordSession(launch, arguments);
	}

	private DStep findStepByEventType(String eventType) {
		List<DStep> steps = dao.findAll(DStep.class);
		for (DStep step : steps) {
			if (eventType.equals(step.getEventType())) {
				return step;
			}
		}
		return null;
	}

}