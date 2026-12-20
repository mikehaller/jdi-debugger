package com.smartwerkz.debugger;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.util.Collection;
import java.util.List;
import java.util.Map;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.springframework.context.support.ClassPathXmlApplicationContext;

import com.smartwerkz.debugger.dao.BaseDao;
import com.smartwerkz.debugger.model.DRun;
import com.smartwerkz.debugger.model.DStep;
import com.smartwerkz.debugger.model.DVariable;
import com.sun.jdi.Bootstrap;
import com.sun.jdi.VirtualMachine;
import com.sun.jdi.VirtualMachineManager;
import com.sun.jdi.connect.Connector;
import com.sun.jdi.connect.LaunchingConnector;
import com.sun.jdi.connect.Connector.Argument;

/**
 * End-to-end test: launches the debuggee {@code com.smartwerkz.debuggee.TestMain}
 * in a child JVM via JDI, records the whole session and verifies what was
 * persisted.
 *
 * The test is headless and non-interactive: the debuggee never reads from
 * stdin and exits on its own, which triggers a VMDisconnectEvent and ends
 * {@code Debugger.recordSession()}. As a safety net against hangs, the test
 * carries a JUnit timeout (see GitHub issues #2 and #3).
 */
public class JvmDiTest {

	private static final long TEST_TIMEOUT_MS = 60_000;

	private static final String DEBUGGEE_MAIN_CLASS = "com.smartwerkz.debuggee.TestMain";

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
	public void testRecordDebugSession() throws Exception {
		LaunchingConnector launchingConnector = getLaunchingConnector();
		final Map<String, Argument> arguments = launchingConnector
				.defaultArguments();
		arguments.get("main").setValue(DEBUGGEE_MAIN_CLASS);
		// Debuggee classpath: the compiled main sources of this project.
		// (The original test hardcoded a Windows path; see GitHub issue #3.)
		arguments.get("options").setValue(
				"-cp " + new File("target/classes").getAbsolutePath());
		final VirtualMachine launch = launchingConnector.launch(arguments);

		// Blocks until the debuggee exits and the VM disconnects.
		Long runId = debugger.recordSession(launch, arguments);
		assertNotNull(runId);

		DRun run = debugger.getRun(runId);
		assertNotNull(run);
		assertNotNull("run must be closed when the VM disconnected",
				run.getAbsoluteEndTimestamp());
		assertTrue("session must have recorded JDI events",
				run.getEventCount() > 0);

		List<DStep> steps = dao.findAll(DStep.class);
		assertFalse("session must have recorded steps", steps.isEmpty());
		boolean sawDebuggeeStep = false;
		for (DStep step : steps) {
			if (DEBUGGEE_MAIN_CLASS.equals(step.getDeclaringType())) {
				sawDebuggeeStep = true;
			}
		}
		assertTrue("expected steps inside the debuggee", sawDebuggeeStep);

		boolean sawLoopVariable = false;
		boolean sawLoopVariableInMainFrame = false;
		Collection<DVariable> variables = dao.findAll(DVariable.class);
		for (DVariable variable : variables) {
			if ("x".equals(variable.getName())) {
				sawLoopVariable = true;
				assertEquals("int", variable.getTypeName());
				assertNotNull("frame depth must be recorded", variable
						.getFrameDepth());
				if (variable.getFrameDepth() == 0
						&& variable.getStep() != null
						&& DEBUGGEE_MAIN_CLASS.equals(variable.getStep()
								.getDeclaringType())) {
					sawLoopVariableInMainFrame = true;
				}
			}
		}
		assertTrue("expected the debuggee's loop variable 'x' to be recorded",
				sawLoopVariable);
		assertTrue("expected 'x' in the main frame at depth 0",
				sawLoopVariableInMainFrame);

		// Issue #6: every step must snapshot ALL visible frames, so the
		// caller's state is answerable from the step record itself. Find the
		// doAnotherThing step recorded with i=2 and check its caller frame.
		boolean sawCallerFrameOnCalleeStep = false;
		for (DVariable variable : variables) {
			if (!"i".equals(variable.getName())
					|| !"2".equals(variable.getValue())
					|| variable.getFrameDepth() == null
					|| variable.getFrameDepth() != 0) {
				continue;
			}
			DStep calleeStep = variable.getStep();
			// The caller frame (depth 1) of the same step must hold x=2.
			boolean callerHasX = false;
			for (DVariable other : variables) {
				if (other.getStep() != null
						&& other.getStep().getId().equals(calleeStep.getId())
						&& "x".equals(other.getName())
						&& "2".equals(other.getValue())
						&& Integer.valueOf(1).equals(other.getFrameDepth())) {
					callerHasX = true;
				}
			}
			if (callerHasX) {
				sawCallerFrameOnCalleeStep = true;
			}
		}
		assertTrue(
				"expected the caller frame's x=2 to be recorded on the "
						+ "doAnotherThing(i=2) step itself (issue #6)",
				sawCallerFrameOnCalleeStep);
	}

	private LaunchingConnector getLaunchingConnector() {
		final VirtualMachineManager vmm = Bootstrap.virtualMachineManager();
		final List<Connector> allConnectors = vmm.allConnectors();
		for (final Connector connector : allConnectors) {
			if ("com.sun.jdi.CommandLineLaunch".equals(connector.name())) {
				final LaunchingConnector launchingConnector = (LaunchingConnector) connector;
				return launchingConnector;
			}
		}
		throw new RuntimeException("Could not find Launching Connector");
	}

}