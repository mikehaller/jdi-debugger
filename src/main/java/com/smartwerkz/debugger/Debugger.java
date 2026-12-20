package com.smartwerkz.debugger;

import java.util.Collection;
import java.util.LinkedList;
import java.util.List;
import java.util.Map;

import org.apache.commons.logging.Log;
import org.apache.commons.logging.LogFactory;

import com.smartwerkz.debugger.dao.DebuggerDao;
import com.smartwerkz.debugger.model.DMethod;
import com.smartwerkz.debugger.model.DRun;
import com.smartwerkz.debugger.model.DStep;
import com.smartwerkz.debugger.model.DThread;
import com.smartwerkz.debugger.model.DVariable;
import com.sun.jdi.AbsentInformationException;
import com.sun.jdi.IncompatibleThreadStateException;
import com.sun.jdi.LocalVariable;
import com.sun.jdi.StackFrame;
import com.sun.jdi.ThreadReference;
import com.sun.jdi.Value;
import com.sun.jdi.VirtualMachine;
import com.sun.jdi.connect.Connector.Argument;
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
import com.sun.jdi.request.EventRequestManager;
import com.sun.jdi.request.MethodEntryRequest;
import com.sun.jdi.request.StepRequest;

public class Debugger {

	private static final Log log = LogFactory.getLog(Debugger.class);

	private List<DMethod> methods = new LinkedList<DMethod>();
	private List<DStep> steps = new LinkedList<DStep>();

	private DebuggerDao debuggerDao;

	public void setDebuggerDao(DebuggerDao debuggerDao) {
		this.debuggerDao = debuggerDao;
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
					}
					if (event instanceof ExceptionEvent) {
						ExceptionEvent exceptionEvent = (ExceptionEvent) event;
						if (log.isTraceEnabled()) {
							log.trace("Exception: "
									+ exceptionEvent.exception().type());
						}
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
					}
					if (event instanceof StepEvent) {
						StepEvent stepEvent = (StepEvent) event;

						// Persist
						final DStep dStep = new DStep();
						dStep.setAbsolutetimestamp(System.currentTimeMillis());
						dStep.setCodeIndex(stepEvent.location().codeIndex());
						dStep.setDeclaringType(stepEvent.location()
								.declaringType().name());
						dStep.setLineNumber(stepEvent.location().lineNumber());
						dStep.setMethodName(stepEvent.location().method()
								.name());
						dStep.setRelativeTimestamp(System.currentTimeMillis()
								- startTime);
						dStep.setRun(dRun);
						dStep.setStackFrameDepth(stepEvent.thread()
								.frameCount());
						debuggerDao.save(dStep);
						steps.add(dStep);

						if (log.isTraceEnabled()) {
							log.trace("Step: " + dStep.printShortLine());
						}

						StackFrame frame = stepEvent.thread().frame(0);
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
							dVariable.setName(localVariable.name());
							dVariable.setValue(value.toString());
							dVariable.setTypeName(value.type().name());
							debuggerDao.save(dVariable);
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

}
