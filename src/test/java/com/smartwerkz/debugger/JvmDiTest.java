package com.smartwerkz.debugger;

import static org.junit.Assert.assertEquals;

import java.util.Collection;
import java.util.List;
import java.util.Map;

import org.junit.After;
import org.junit.Before;
import org.junit.Ignore;
import org.junit.Test;
import org.springframework.context.support.ClassPathXmlApplicationContext;

import com.smartwerkz.debugger.model.DRun;
import com.smartwerkz.debugger.model.DStep;
import com.smartwerkz.debugger.model.DVariable;
import com.sun.jdi.Bootstrap;
import com.sun.jdi.VirtualMachine;
import com.sun.jdi.VirtualMachineManager;
import com.sun.jdi.connect.Connector;
import com.sun.jdi.connect.LaunchingConnector;
import com.sun.jdi.connect.Connector.Argument;

@Ignore("Spring config SpringApplicationContext-Development.xml is missing from the archived source; testBootstrap additionally hardcodes a Windows debuggee classpath (C:/workspaces/33rc1-Spielwiese/...) and golden JDI event counts - environment-locked. Kept for the archive; compilation errors fixed.")
public class JvmDiTest {

	private ClassPathXmlApplicationContext ctx;

	private Debugger debugger;

	@Before
	public void setup() {
		ctx = new ClassPathXmlApplicationContext(
				new String[] { "SpringApplicationContext-Development.xml" });
		debugger = (Debugger) ctx.getBean("debugger");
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
	public void testBootstrap() throws Exception {
		LaunchingConnector launchingConnector = getLaunchingConnector();
		final Map<String, Argument> arguments = launchingConnector
				.defaultArguments();
		arguments.get("main").setValue("com.smartwerkz.debuggee.TestMain");
		String cp = "-cp C:/workspaces/33rc1-Spielwiese/JDI-Spielwiese/target/classes";
		arguments.get("options").setValue(cp);
		final VirtualMachine launch = launchingConnector.launch(arguments);
		Long runId = debugger.recordSession(launch, arguments);

		DRun run = debugger.getRun(runId);
		assertEquals(105L, run.getEventCount().longValue());

		DStep step50 = debugger.getStep(50L);
		assertEquals("doSomething", step50.getMethodName());
		assertEquals(23, step50.getLineNumber().intValue());
		assertEquals(13L, step50.getCodeIndex().longValue());
		assertEquals(2, step50.getStackFrameDepth().intValue());

		Collection<DVariable> variables = debugger.getVariables(50L);
		assertEquals(1, variables.size());
		DVariable variable = variables.iterator().next();
		assertEquals("x", variable.getName());
		assertEquals("2", variable.getValue());
		assertEquals("int", variable.getTypeName());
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
		throw new RuntimeException("Could find Launching Connector");
	}

}
