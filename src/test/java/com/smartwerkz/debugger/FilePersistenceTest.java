package com.smartwerkz.debugger;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.util.Map;

import org.junit.After;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;
import org.springframework.context.support.ClassPathXmlApplicationContext;

import com.smartwerkz.debugger.dao.BaseDao;
import com.smartwerkz.debugger.model.DStep;
import com.smartwerkz.debugger.query.TimeTravelQuery;
import com.sun.jdi.Bootstrap;
import com.sun.jdi.VirtualMachine;
import com.sun.jdi.VirtualMachineManager;
import com.sun.jdi.connect.Connector;
import com.sun.jdi.connect.Connector.Argument;
import com.sun.jdi.connect.LaunchingConnector;

/**
 * Proves that file-backed persistence works: record a session into an H2
 * file database, close the context, reopen it and verify the recording is
 * still queryable - including via the {@link TimeTravelQuery} API. Also
 * gives a first impression of the storage a session consumes.
 */
public class FilePersistenceTest {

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
	public void testRecordingSurvivesContextCloseAndReopen()
			throws Exception {
		String dbPath = new File(folder.getRoot(), "recording")
				.getAbsolutePath();
		System.setProperty("debugger.db.file", dbPath);

		Long runId;
		int stepCount;

		// --- First open: record a session. ---
		ctx = new ClassPathXmlApplicationContext(
				new String[] { "SpringApplicationContext-File.xml" });
		try {
			Debugger debugger = (Debugger) ctx.getBean("debugger");
			BaseDao dao = (BaseDao) ctx.getBean("debuggerDao");

			LaunchingConnector connector = getLaunchingConnector();
			Map<String, Argument> arguments = connector.defaultArguments();
			arguments.get("main").setValue(DEBUGGEE_MAIN_CLASS);
			arguments.get("options").setValue(
					"-cp " + new File("target/classes")
							.getAbsolutePath());
			VirtualMachine launch = connector.launch(arguments);
			runId = debugger.recordSession(launch, arguments);

			stepCount = dao.findAll(DStep.class).size();
			assertTrue("session must have recorded steps", stepCount > 0);
		} finally {
			ctx.close();
			ctx = null;
		}

		// --- Second open: the recording must still be there. ---
		ctx = new ClassPathXmlApplicationContext(
				new String[] { "SpringApplicationContext-File.xml" });
		try {
			BaseDao dao = (BaseDao) ctx.getBean("debuggerDao");
			TimeTravelQuery query = (TimeTravelQuery) ctx
					.getBean("timeTravelQuery");

			assertEquals("step count must survive reopen", stepCount,
					dao.findAll(DStep.class).size());

			// The canonical query must work against the reopened database.
			DStep moment = query.findMoment(runId, "doAnotherThing", "i", "2");
			assertNotNull("query must work after reopen", moment);
		} finally {
			ctx.close();
			ctx = null;
		}

		// Storage impression: the file database must exist and be non-trivial.
		File base = new File(dbPath).getAbsoluteFile();
		File[] dbFiles = base.getParentFile().listFiles();
		long totalBytes = 0;
		int fileCount = 0;
		if (dbFiles != null) {
			for (File file : dbFiles) {
				if (file.getName().startsWith(base.getName())) {
					totalBytes += file.length();
					fileCount++;
				}
			}
		}
		assertTrue("database files must exist", fileCount > 0);
		assertTrue("database must have content", totalBytes > 0);
		System.out.println("FilePersistenceTest: recording of " + stepCount
				+ " steps occupies " + (totalBytes / 1024) + " KB in "
				+ fileCount + " file(s)");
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