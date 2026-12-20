package com.smartwerkz.debugger.query;

import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.PrintStream;
import java.util.Map;

import org.junit.After;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;
import org.springframework.context.support.ClassPathXmlApplicationContext;

import com.smartwerkz.debugger.Debugger;
import com.sun.jdi.Bootstrap;
import com.sun.jdi.VirtualMachine;
import com.sun.jdi.VirtualMachineManager;
import com.sun.jdi.connect.Connector;
import com.sun.jdi.connect.Connector.Argument;
import com.sun.jdi.connect.LaunchingConnector;

/**
 * End-to-end test of the {@link QueryMain} CLI: record a TestMain session
 * into a file database, close it, then query it through the CLI in each of
 * its modes and check the printed answers.
 */
public class QueryMainTest {

	private static final long TEST_TIMEOUT_MS = 60_000;

	private static final String DEBUGGEE_MAIN_CLASS = "com.smartwerkz.debuggee.TestMain";

	@Rule
	public TemporaryFolder folder = new TemporaryFolder();

	private ClassPathXmlApplicationContext ctx;

	@After
	public void shutdown() {
		if (ctx != null) {
			ctx.close();
			ctx = null;
		}
		System.clearProperty("debugger.db.file");
	}

	@Test(timeout = TEST_TIMEOUT_MS)
	public void testQueryMainModes() throws Exception {
		String dbPath = new File(folder.getRoot(), "recording")
				.getAbsolutePath();
		System.setProperty("debugger.db.file", dbPath);

		Long runId;

		// Record a session into the file database, then close it.
		ctx = new ClassPathXmlApplicationContext(
				new String[] { "SpringApplicationContext-File.xml" });
		try {
			Debugger debugger = (Debugger) ctx.getBean("debugger");
			LaunchingConnector connector = getLaunchingConnector();
			Map<String, Argument> arguments = connector.defaultArguments();
			arguments.get("main").setValue(DEBUGGEE_MAIN_CLASS);
			arguments.get("options").setValue(
					"-cp " + new File("target/classes")
							.getAbsolutePath());
			VirtualMachine launch = connector.launch(arguments);
			runId = debugger.recordSession(launch, arguments);
		} finally {
			ctx.close();
			ctx = null;
		}
		assertNotNull(runId);

		// --list-runs
		String output = capture(
				new String[] { "-db", dbPath, "--list-runs" });
		assertTrue(output, output.contains("events"));
		assertTrue(output, output.contains("steps"));

		// --run <id>
		output = capture(new String[] { "-db", dbPath, "--run",
				runId.toString() });
		assertTrue(output, output.contains("steps"));
		assertTrue(output, output.contains("doAnotherThing"));

		// --steps
		output = capture(new String[] { "-db", dbPath, "--steps" });
		assertTrue(output, output.contains("doAnotherThing"));

		// The canonical question: x when doAnotherThing ran with i == 2.
		output = capture(new String[] { "-db", dbPath, "--at-method",
				"doAnotherThing", "--when", "i=2", "--show", "x" });
		assertTrue(output, output.contains("x = 2"));
		assertTrue(output, output.contains("frame 1"));

		// ... and foo is not visible at that moment.
		output = capture(new String[] { "-db", dbPath, "--at-method",
				"doAnotherThing", "--when", "i=2", "--show", "foo" });
		assertTrue(output, output.contains("not visible"));

		// When did foo first become visible?
		output = capture(new String[] { "-db", dbPath, "--first-seen",
				"foo" });
		assertTrue(output, output.contains("first visible"));
		assertTrue(output, output.contains("\"bar\""));
	}

	private String capture(String[] args) throws Exception {
		PrintStream original = System.out;
		ByteArrayOutputStream bytes = new ByteArrayOutputStream();
		try {
			System.setOut(new PrintStream(bytes, true, "UTF-8"));
			QueryMain.main(args);
		} finally {
			System.setOut(original);
		}
		return bytes.toString("UTF-8");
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