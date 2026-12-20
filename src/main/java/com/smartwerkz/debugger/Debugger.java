package com.smartwerkz.debugger;

import java.io.File;
import java.net.URL;
import java.net.URLClassLoader;
import java.util.Collection;
import java.util.LinkedList;
import java.util.List;
import java.util.Map;

import org.apache.commons.logging.Log;
import org.apache.commons.logging.LogFactory;
import org.springframework.context.support.ClassPathXmlApplicationContext;

import com.smartwerkz.debugger.dao.DebuggerDao;
import com.smartwerkz.debugger.model.DMethod;
import com.smartwerkz.debugger.model.DRun;
import com.smartwerkz.debugger.model.DStep;
import com.smartwerkz.debugger.model.DThread;
import com.smartwerkz.debugger.model.DVariable;
import com.sun.jdi.AbsentInformationException;
import com.sun.jdi.Bootstrap;
import com.sun.jdi.Field;
import com.sun.jdi.IncompatibleThreadStateException;
import com.sun.jdi.LocalVariable;
import com.sun.jdi.ReferenceType;
import com.sun.jdi.StackFrame;
import com.sun.jdi.ThreadReference;
import com.sun.jdi.Value;
import com.sun.jdi.VirtualMachine;
import com.sun.jdi.VirtualMachineManager;
import com.sun.jdi.connect.Connector;
import com.sun.jdi.connect.Connector.Argument;
import com.sun.jdi.connect.LaunchingConnector;
import com.sun.jdi.event.BreakpointEvent;
import com.sun.jdi.event.ClassPrepareEvent;
import com.sun.jdi.event.ClassUnloadEvent;
import com.sun.jdi.event.Event;
import com.sun.jdi.event.EventQueue;
import com.sun.jdi.event.EventSet;
import com.sun.jdi.event.ExceptionEvent;
import com.sun.jdi.event.LocatableEvent;
import com.sun.jdi.event.MethodEntryEvent;
import com.sun.jdi.event.MethodExitEvent;
import com.sun.jdi.event.MonitorContendedEnterEvent;
import com.sun.jdi.event.MonitorContendedEnteredEvent;
import com.sun.jdi.event.MonitorWaitEvent;
import com.sun.jdi.event.MonitorWaitedEvent;
import com.sun.jdi.event.StepEvent;
import com.sun.jdi.event.ThreadDeathEvent;
import com.sun.jdi.event.ThreadStartEvent;
import com.sun.jdi.event.VMDeathEvent;
import com.sun.jdi.event.VMDisconnectEvent;
import com.sun.jdi.event.VMStartEvent;
import com.sun.jdi.event.WatchpointEvent;
import com.sun.jdi.request.ClassPrepareRequest;
import com.sun.jdi.request.EventRequestManager;
import com.sun.jdi.request.ExceptionRequest;
import com.sun.jdi.request.MethodEntryRequest;
import com.sun.jdi.request.ModificationWatchpointRequest;
import com.sun.jdi.request.MonitorContendedEnterRequest;
import com.sun.jdi.request.StepRequest;

public class Debugger {

	private static final Log log = LogFactory.getLog(Debugger.class);

	private List<DMethod> methods = new LinkedList<DMethod>();
	private List<DStep> steps = new LinkedList<DStep>();

	private DebuggerDao debuggerDao;

	/** Breakpoint specs: [classNamePattern, methodNamePattern]. */
	private final List<String[]> breakpointSpecs = new LinkedList<String[]>();

	/** Watchpoint specs: [className, fieldName]. */
	private final List<String[]> watchpointSpecs = new LinkedList<String[]>();

	public void setDebuggerDao(DebuggerDao debuggerDao) {
		this.debuggerDao = debuggerDao;
	}

	/**
	 * Register a method-entry breakpoint to be armed when recording starts.
	 * The class name must match the debuggee class exactly (dots, not
	 * slashes). Hit breakpoints are persisted as DStep rows with eventType
	 * "BREAKPOINT"; the event loop resumes the target automatically, so no
	 * interactivity is required.
	 */
	public void addBreakpoint(String className, String methodName) {
		breakpointSpecs.add(new String[] { className, methodName });
	}

	/**
	 * Register a field watchpoint to be armed as soon as the given class is
	 * prepared. Hits are persisted as DStep rows with eventType
	 * "WATCHPOINT"; the event loop resumes the target automatically.
	 */
	public void addWatchpoint(String className, String fieldName) {
		watchpointSpecs.add(new String[] { className, fieldName });
	}

	public long recordSession(final VirtualMachine launch,
			final Map<String, Argument> arguments) throws InterruptedException,
			IncompatibleThreadStateException, AbsentInformationException {

		long eventCount = 0;

		if (log.isInfoEnabled()) {
			log.info("Recording a new debuggin sessions");
		}

		// 
		long startTime = System.currentTimeMillis();
		final DRun dRun = new DRun();
		dRun.setAbsoluteStartTimestamp(startTime);
		dRun.setArguments(ConverterUtils.convertToArguments(dRun, arguments));
		debuggerDao.save(dRun);

		// JDI Init
		new ConsoleWriter(launch.process().getInputStream());
		new ConsoleWriter(launch.process().getErrorStream());
		final EventQueue eventQueue = launch.eventQueue();
		EventRequestManager eventRequestManager = launch.eventRequestManager();
		MethodEntryRequest methodEntryRequest = eventRequestManager
				.createMethodEntryRequest();
		methodEntryRequest.addClassExclusionFilter("java.*");
		methodEntryRequest.addClassExclusionFilter("sun.*");
		// Modern JVM (9+) internals were not a thing in 2007; exclude them too
		// so we don't try to record JDK-internal machinery.
		methodEntryRequest.addClassExclusionFilter("jdk.*");
		methodEntryRequest.addClassExclusionFilter("javax.*");
		methodEntryRequest.enable();

		// Exception and monitor-contention events are NOT delivered unless
		// explicitly requested - arm them so they get recorded.
		ExceptionRequest exceptionRequest = eventRequestManager
				.createExceptionRequest(null, true, true);
		exceptionRequest.enable();
		MonitorContendedEnterRequest monitorContendedEnterRequest = eventRequestManager
				.createMonitorContendedEnterRequest();
		monitorContendedEnterRequest.enable();
		// Class preparation events are NOT delivered unless requested -
		// needed to arm watchpoints on classes loaded after we attached.
		ClassPrepareRequest classPrepareRequest = eventRequestManager
				.createClassPrepareRequest();
		classPrepareRequest.enable();

		// Arm watchpoints for target classes that were prepared BEFORE we
		// attached (the debuggee's main class usually is); the
		// ClassPrepareEvent handler covers the rest.
		for (final String[] spec : watchpointSpecs) {
			for (final ReferenceType type : launch.allClasses()) {
				if (spec[0].equals(type.name())) {
					armWatchpoint(eventRequestManager, type, spec[1]);
				}
			}
		}

		// Stepping Loop
		while (true) {
			final EventSet eventSet = eventQueue.remove();
			for (final Event event : eventSet) {
				eventCount++;
				if (log.isTraceEnabled()) {
					log.trace("JDI Event " + eventCount + ": " + event);
				}
				if (event instanceof ClassPrepareEvent) {
					ClassPrepareEvent classPrepareEvent = (ClassPrepareEvent) event;
					if (log.isTraceEnabled()) {
						log.trace("Class Prepare: "
								+ classPrepareEvent.referenceType().name());
					}
					// Arm configured watchpoints as soon as their class
					// is prepared.
					final String preparedName = classPrepareEvent
							.referenceType().name();
					for (final String[] spec : watchpointSpecs) {
						if (spec[0].equals(preparedName)) {
							armWatchpoint(eventRequestManager,
									classPrepareEvent.referenceType(), spec[1]);
						}
					}
				}
				if (event instanceof ClassUnloadEvent) {
					ClassUnloadEvent classUnloadEvent = (ClassUnloadEvent) event;
					if (log.isTraceEnabled()) {
						log.trace("Class Unload: "
								+ classUnloadEvent.className());
					}
				}
				if (event instanceof ThreadDeathEvent) {
					ThreadDeathEvent threadDeathEvent = (ThreadDeathEvent) event;
					if (log.isTraceEnabled()) {
						log.trace("Thread Death: " + threadDeathEvent.thread());
					}
				}
				if (event instanceof ThreadStartEvent) {
					ThreadStartEvent threadStartEvent = (ThreadStartEvent) event;
					if (log.isTraceEnabled()) {
						log.trace("Thread Start: " + threadStartEvent.thread());
					}
				}
				if (event instanceof VMStartEvent) {
					startTime = System.currentTimeMillis();
					VMStartEvent startEvent = (VMStartEvent) event;
					ThreadReference thread = startEvent.thread();
					DThread dThread = new DThread();
					dThread.setRun(dRun);
					dThread.setName(thread.name());
					debuggerDao.save(dThread);

					StepRequest stepRequest = eventRequestManager
							.createStepRequest(startEvent.thread(),
									StepRequest.STEP_MIN, StepRequest.STEP_INTO);
					stepRequest.addClassExclusionFilter("java.*");
					stepRequest.addClassExclusionFilter("sun.*");
					stepRequest.addClassExclusionFilter("jdk.*");
					stepRequest.addClassExclusionFilter("javax.*");
					stepRequest.enable();
				}
				if (event instanceof VMDeathEvent) {
					if (log.isDebugEnabled()) {
						log.debug("VM Death event");
					}
				}
				if (event instanceof VMDisconnectEvent) {
					if (log.isInfoEnabled()) {
						log.info("Closing VM connection");
					}
					dRun.setAbsoluteEndTimestamp(System.currentTimeMillis());
					dRun.setEventCount(eventCount);
					debuggerDao.merge(dRun);
					return dRun.getId();
				}
				if (event instanceof LocatableEvent) {
					LocatableEvent locatableEvent = (LocatableEvent) event;
					if (log.isTraceEnabled()) {
						log.trace("Location: " + locatableEvent.location());
					}
					if (event instanceof BreakpointEvent) {
						BreakpointEvent breakpointEvent = (BreakpointEvent) event;
						if (log.isTraceEnabled()) {
							log.trace("Breakppoint: "
									+ breakpointEvent.location());
						}
						// The breakpoint request can only filter by class,
						// so match the method name here and ignore hits
						// outside the registered breakpoint specs.
						if (isRegisteredBreakpointHit(
								breakpointEvent.location().declaringType()
										.name(),
								breakpointEvent.location().method().name())) {
							DStep dStep = newLocatableStep(dRun, startTime,
									breakpointEvent, "BREAKPOINT", null);
							debuggerDao.save(dStep);
							steps.add(dStep);
						}
					}
					if (event instanceof ExceptionEvent) {
						ExceptionEvent exceptionEvent = (ExceptionEvent) event;
						if (log.isTraceEnabled()) {
							log.trace("Exception: "
									+ exceptionEvent.exception().type());
						}
						DStep dStep = newLocatableStep(dRun, startTime,
								exceptionEvent, "EXCEPTION",
								exceptionEvent.exception().type().name());
						debuggerDao.save(dStep);
						steps.add(dStep);
					}
					if (event instanceof MethodExitEvent) {
						MethodExitEvent methodExitEvent = (MethodExitEvent) event;
						if (log.isTraceEnabled()) {
							log.trace("Method Exit: "
									+ methodExitEvent.method());
						}
					}
					if (event instanceof MonitorContendedEnteredEvent) {
						MonitorContendedEnteredEvent monitorContendedEnteredEvent = (MonitorContendedEnteredEvent) event;
						if (log.isTraceEnabled()) {
							log.trace("Monitor Contended Entered: "
									+ monitorContendedEnteredEvent.monitor());
						}
					}
					if (event instanceof MonitorContendedEnterEvent) {
						MonitorContendedEnterEvent monitorContendedEnterEvent = (MonitorContendedEnterEvent) event;
						if (log.isTraceEnabled()) {
							log.trace("Monitor Contended Enter: "
									+ monitorContendedEnterEvent.monitor());
						}
						DStep dStep = newLocatableStep(dRun, startTime,
								monitorContendedEnterEvent, "MONITOR_CONTENDED",
								"contending thread: "
										+ monitorContendedEnterEvent.thread().name());
						debuggerDao.save(dStep);
						steps.add(dStep);
					}
					if (event instanceof MonitorWaitedEvent) {
						MonitorWaitedEvent monitorWaitedEvent = (MonitorWaitedEvent) event;
						if (log.isTraceEnabled()) {
							log.trace("Monitor Waited: "
									+ monitorWaitedEvent.monitor());
						}
					}
					if (event instanceof MonitorWaitEvent) {
						MonitorWaitEvent monitorWaitEvent = (MonitorWaitEvent) event;
						if (log.isTraceEnabled()) {
							log.trace("Monitor Wait: "
									+ monitorWaitEvent.monitor());
						}
					}
					if (event instanceof WatchpointEvent) {
						WatchpointEvent watchpointEvent = (WatchpointEvent) event;
						if (log.isTraceEnabled()) {
							log.trace("Watchpoint: "
									+ watchpointEvent.field().name() + "="
									+ watchpointEvent.valueCurrent());
						}
						DStep dStep = newLocatableStep(dRun, startTime,
								watchpointEvent, "WATCHPOINT",
								watchpointEvent.field().name() + " = "
										+ watchpointEvent.valueCurrent());
						debuggerDao.save(dStep);
						steps.add(dStep);
					}
					if (event instanceof MethodEntryEvent) {
						MethodEntryEvent methodEntryEvent = (MethodEntryEvent) event;
						DMethod method = new DMethod();
						method.setRun(dRun);
						method.setDeclaringTypeName(methodEntryEvent.method()
								.declaringType().name());
						method.setName(methodEntryEvent.method().name());
						method.setGenericSignature(methodEntryEvent.method()
								.genericSignature());
						method.setReturnTypeName(methodEntryEvent.method()
								.returnTypeName());
						method.setSignature(methodEntryEvent.method()
								.signature());
						if (!methods.contains(method)) {
							if (log.isTraceEnabled()) {
								log.trace("Entering new method "
										+ method.getName());
							}
							debuggerDao.save(method);
							methods.add(method);
						} else {
							log.trace("Entering known method "
									+ method.getName());
						}
						// Configured breakpoints: method-entry breakpoints
						// fire MethodEntryEvents, so match class + method
						// name here and record the hit.
						if (isRegisteredBreakpointHit(
								methodEntryEvent.method().declaringType()
										.name(),
								methodEntryEvent.method().name())) {
							DStep dStep = newLocatableStep(dRun, startTime,
									methodEntryEvent, "BREAKPOINT", null);
							debuggerDao.save(dStep);
							steps.add(dStep);
						}
					}
					if (event instanceof StepEvent) {
						StepEvent stepEvent = (StepEvent) event;

						// Persist
						final DStep dStep = newLocatableStep(dRun, startTime,
								stepEvent, "STEP", null);
						debuggerDao.save(dStep);
						steps.add(dStep);

						if (log.isTraceEnabled()) {
							log.trace("Step: " + dStep.printShortLine());
						}

						// Snapshot ALL visible stack frames, not just the
						// top one, so point-in-time questions about caller
						// frames can be answered from this single step record
						// (issue #6).
						final int frameCount = stepEvent.thread().frameCount();
						for (int depth = 0; depth < frameCount; depth++) {
							StackFrame frame = stepEvent.thread().frame(depth);
							List<LocalVariable> visibleVariables = frame
									.visibleVariables();
							for (LocalVariable localVariable : visibleVariables) {
								// TODO: How to find Deltas
								Value value = frame.getValue(localVariable);
								if (value == null) {
									// Local not yet initialized on this step - skip it.
									// (Modern JVMs report more visible-but-uninitialized
									// locals than the 2007 JVMs this code was written for.)
									continue;
								}
// System.out.println("\t\tLocal Variable: "
// + localVariable.name() + " = " + value);
								final DVariable dVariable = new DVariable();
								dVariable.setRun(dRun);
								dVariable.setStep(dStep);
								dVariable.setFrameDepth(depth);
								dVariable.setName(localVariable.name());
								dVariable.setValue(value.toString());
								dVariable.setTypeName(value.type().name());
								debuggerDao.save(dVariable);
							}
						}
					}
				}
			}
			if (log.isTraceEnabled()) {
				log.trace("Resuming");
			}
			eventSet.resume();
		}
	}

	/**
	 * Check whether a (class, method) pair hits one of the registered
	 * breakpoint specs. Both must match exactly.
	 */
	private boolean isRegisteredBreakpointHit(String className,
			String methodName) {
		for (final String[] spec : breakpointSpecs) {
			if (spec[0].equals(className) && spec[1].equals(methodName)) {
				return true;
			}
		}
		return false;
	}

	/** Enable a modification watchpoint on the given field, if present. */
	private void armWatchpoint(EventRequestManager requestManager,
			ReferenceType type, String fieldName)
			throws AbsentInformationException {
		Field field = type.fieldByName(fieldName);
		if (field == null) {
			if (log.isWarnEnabled()) {
				log.warn("No field " + fieldName + " on " + type.name());
			}
			return;
		}
		ModificationWatchpointRequest watchpointRequest = requestManager
				.createModificationWatchpointRequest(field);
		watchpointRequest.enable();
		if (log.isInfoEnabled()) {
			log.info("Armed watchpoint on " + type.name() + "." + fieldName);
		}
	}

	/**
	 * Build a DStep for a locatable JDI event (step, breakpoint, exception,
	 * watchpoint, monitor contention...), stamped with the given event type.
	 */
	private DStep newLocatableStep(DRun dRun, long startTime,
			LocatableEvent event, String eventType, String note)
			throws IncompatibleThreadStateException {
		final DStep dStep = new DStep();
		dStep.setAbsolutetimestamp(System.currentTimeMillis());
		dStep.setRelativeTimestamp(System.currentTimeMillis() - startTime);
		dStep.setRun(dRun);
		dStep.setEventType(eventType);
		dStep.setNote(note);
		dStep.setStackFrameDepth(event.thread().frameCount());
		dStep.setCodeIndex(event.location().codeIndex());
		dStep.setDeclaringType(event.location().declaringType().name());
		dStep.setLineNumber(event.location().lineNumber());
		dStep.setMethodName(event.location().method().name());
		return dStep;
	}

	public DRun getRun(Long runId) {
		DRun run = debuggerDao.find(DRun.class, runId);
		return run;
	}

	public DStep getStep(Long stepId) {
		return debuggerDao.find(DStep.class, stepId);
	}

	public Collection<DVariable> getVariables(Long stepId) {
		return debuggerDao.findVariablesForStep(stepId);
	}

	/**
	 * CLI entry point: launches the given debuggee main class as a child
	 * JVM, records the full debug session (steps, variables, breakpoints,
	 * watchpoints, exceptions, monitor contention) and prints a summary
	 * when the debuggee exits.
	 *
	 * Usage: Debugger [-cp <debuggee-classpath>] [-db <database-file>]
	 * <main-class>
	 *
	 * With -db, recordings persist in a file-backed H2 database at the given
	 * path (schema is updated, never dropped) and the launcher reports the
	 * storage used by the session. Without -db, an in-memory database is used
	 * and the recording is gone when the process exits.
	 *
	 * Note: JDI's launching connector cannot pass arguments to the
	 * debuggee's main() - extra command line arguments are ignored with a
	 * warning.
	 */
	public static void main(String[] args) throws Exception {
		String debuggeeClasspath = defaultDebuggeeClasspath();
		String databaseFile = null;
		int index = 0;
		while (index < args.length && args[index].startsWith("-")) {
			if ("-cp".equals(args[index]) && index + 1 < args.length) {
				debuggeeClasspath = args[index + 1];
				index += 2;
			} else if ("-db".equals(args[index]) && index + 1 < args.length) {
				databaseFile = args[index + 1];
				index += 2;
			} else {
				System.err.println("Unknown or incomplete option: "
						+ args[index]);
				System.exit(1);
				return;
			}
		}
		if (index >= args.length) {
			System.err.println("Usage: Debugger [-cp <debuggee-classpath>] "
					+ "[-db <database-file>] <main-class>");
			System.exit(1);
			return;
		}
		final String mainClass = args[index];
		if (args.length > index + 1) {
			System.err.println("WARNING: JDI's launching connector cannot "
					+ "pass arguments to the debuggee's main(); ignoring "
					+ (args.length - index - 1) + " extra argument(s).");
		}

		if (databaseFile != null) {
			System.setProperty("debugger.db.file", databaseFile);
		}
		ClassPathXmlApplicationContext ctx = new ClassPathXmlApplicationContext(
				 databaseFile != null
						? "SpringApplicationContext-File.xml"
						: "SpringApplicationContext-Development.xml");
		try {
			Debugger debugger = (Debugger) ctx.getBean("debugger");

			VirtualMachineManager vmm = Bootstrap.virtualMachineManager();
			LaunchingConnector connector = null;
			for (Connector candidate : vmm.allConnectors()) {
				if ("com.sun.jdi.CommandLineLaunch"
						.equals(candidate.name())) {
					connector = (LaunchingConnector) candidate;
					break;
				}
			}
			if (connector == null) {
				System.err.println("No JDI launching connector available");
				System.exit(2);
				return;
			}

			Map<String, Argument> arguments = connector.defaultArguments();
			arguments.get("main").setValue(mainClass);
			arguments.get("options").setValue(
					"-cp " + debuggeeClasspath);

			System.out.println("Launching debuggee " + mainClass + " ...");
			VirtualMachine vm = connector.launch(arguments);
			long runId = debugger.recordSession(vm, arguments);
			printSummary(debugger, runId);
			if (databaseFile != null) {
				printStorageUsage(databaseFile);
			}
		} finally {
			ctx.close();
		}
	}

	/**
	 * Report the on-disk storage used by a file-backed H2 database (H2 may
	 * create several files per database, e.g. .h2.db / .trace.db).
	 */
	private static void printStorageUsage(String databaseFile) {
		File base = new File(databaseFile).getAbsoluteFile();
		File directory = base.getParentFile();
		String prefix = base.getName();
		File[] candidates = directory == null ? new File[0] : directory
				.listFiles();
		long totalBytes = 0;
		int fileCount = 0;
		if (candidates != null) {
			for (File candidate : candidates) {
				if (candidate.getName().startsWith(prefix)) {
					totalBytes += candidate.length();
					fileCount++;
				}
			}
		}
		System.out.printf(
				"  storage: %.1f KB in %d file(s) (%s)%n",
				totalBytes / 1024.0, fileCount, base);
	}

	/**
	 * Best-effort debuggee classpath default: the current java.class.path
	 * plus anything visible to URLClassLoader-based classloaders (e.g. the
	 * isolated classloader exec:java uses), so the bundled debuggees work
	 * without an explicit -cp.
	 */
	private static String defaultDebuggeeClasspath() {
		List<String> entries = new LinkedList<String>();
		addAllClasspathEntries(entries, System.getProperty("java.class.path"));
		ClassLoader cl = Debugger.class.getClassLoader();
		while (cl != null) {
			if (cl instanceof URLClassLoader) {
				for (URL url : ((URLClassLoader) cl).getURLs()) {
					try {
						addAllClasspathEntries(entries, new File(
								url.toURI()).getAbsolutePath());
					} catch (Exception e) {
						// ignore non-file URLs
					}
				}
			}
			cl = cl.getParent();
		}
		StringBuilder sb = new StringBuilder();
		for (String entry : entries) {
			if (sb.length() > 0) {
				sb.append(File.pathSeparatorChar);
			}
			sb.append(entry);
		}
		return sb.toString();
	}

	private static void addAllClasspathEntries(List<String> entries,
			String classpath) {
		if (classpath == null) {
			return;
		}
		for (String entry : classpath.split(File.pathSeparator)) {
			if (entry.trim().length() > 0 && !entries.contains(entry)) {
				entries.add(entry);
			}
		}
	}

	private static void printSummary(Debugger debugger, long runId) {
		DRun run = debugger.getRun(runId);
		int stepCount = debugger.debuggerDao.findStepsForRun(runId).size();
		int methodCount = debugger.debuggerDao.findMethodsForRun(runId).size();
		System.out.println("Session recorded: run #" + runId);
		System.out.println("  events : " + run.getEventCount());
		System.out.println("  steps  : " + stepCount);
		System.out.println("  methods: " + methodCount);
	}

}
