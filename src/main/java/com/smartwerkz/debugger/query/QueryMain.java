package com.smartwerkz.debugger.query;

import java.text.DateFormat;
import java.util.Collection;
import java.util.Date;
import java.util.List;

import org.springframework.context.support.ClassPathXmlApplicationContext;

import com.smartwerkz.debugger.dao.BaseDao;
import com.smartwerkz.debugger.dao.DebuggerDao;
import com.smartwerkz.debugger.model.DMethod;
import com.smartwerkz.debugger.model.DRun;
import com.smartwerkz.debugger.model.DStep;
import com.smartwerkz.debugger.model.DVariable;

/**
 * Command line interface to recorded sessions in a file-backed database
 * (see SpringApplicationContext-File.xml). Wraps the plain-JPA
 * {@link TimeTravelQuery} API - no custom DSL, just flags:
 *
 * <pre>
 * Usage: QueryMain [-db &lt;database-file&gt;] &lt;mode&gt;
 *
 * Modes:
 *   --list-runs                       List all recorded sessions
 *   --run &lt;id&gt;                        Summarize one session (default: latest)
 *   --steps                           List all steps of the session
 *   --vars &lt;stepId&gt;                   Show the variables of one step
 *   --at-method &lt;M&gt; --when &lt;v&gt;=&lt;val&gt;
 *        [--show &lt;v&gt;]                 Time-travel query: at the moment
 *                                     method M ran with v == val, show
 *                                     &lt;v&gt; (or just the moment step)
 *   --first-seen &lt;var&gt;                Step where &lt;var&gt; first became visible
 * </pre>
 */
public class QueryMain {

	private static final DateFormat DATE_FORMAT = DateFormat
			.getDateTimeInstance(DateFormat.SHORT, DateFormat.MEDIUM);

	private QueryMain() {
	}

	public static void main(String[] args) throws Exception {
		String databaseFile = "target/debugger-recording";
		String mode = null;
		Long runId = null;
		Long stepId = null;
		String atMethod = null;
		String whenName = null;
		String whenValue = null;
		String showVar = null;
		String firstSeen = null;

		int index = 0;
		while (index < args.length) {
			String arg = args[index];
			if ("-db".equals(arg) && index + 1 < args.length) {
				databaseFile = args[index + 1];
				index += 2;
			} else if ("--list-runs".equals(arg)) {
				mode = "list-runs";
				index++;
			} else if ("--run".equals(arg) && index + 1 < args.length) {
				mode = "run";
				runId = Long.valueOf(args[index + 1]);
				index += 2;
			} else if ("--steps".equals(arg)) {
				mode = "steps";
				index++;
			} else if ("--vars".equals(arg) && index + 1 < args.length) {
				mode = "vars";
				stepId = Long.valueOf(args[index + 1]);
				index += 2;
			} else if ("--at-method".equals(arg) && index + 1 < args.length) {
				mode = "moment";
				atMethod = args[index + 1];
				index += 2;
			} else if ("--when".equals(arg) && index + 1 < args.length) {
				int equals = args[index + 1].indexOf('=');
				if (equals < 0) {
					System.err.println("--when expects <name>=<value>: "
							+ args[index + 1]);
					System.exit(1);
					return;
				}
				whenName = args[index + 1].substring(0, equals);
				whenValue = args[index + 1].substring(equals + 1);
				index += 2;
			} else if ("--show".equals(arg) && index + 1 < args.length) {
				showVar = args[index + 1];
				index += 2;
			} else if ("--first-seen".equals(arg)
					&& index + 1 < args.length) {
				mode = "first-seen";
				firstSeen = args[index + 1];
				index += 2;
			} else {
				System.err.println("Unknown option: " + arg);
				printUsage();
				System.exit(1);
				return;
			}
		}

		if (mode == null) {
			printUsage();
			System.exit(1);
			return;
		}
		if ("moment".equals(mode) && (atMethod == null || whenName == null)) {
			System.err.println("--at-method requires --when <name>=<value>");
			printUsage();
			System.exit(1);
			return;
		}

		System.setProperty("debugger.db.file", databaseFile);
		ClassPathXmlApplicationContext ctx = new ClassPathXmlApplicationContext(
				"SpringApplicationContext-File.xml");
		try {
			DebuggerDao dao = (DebuggerDao) ctx.getBean("debuggerDao");
			TimeTravelQuery query = (TimeTravelQuery) ctx
					.getBean("timeTravelQuery");

			if ("list-runs".equals(mode)) {
				printRuns(dao);
			} else if ("run".equals(mode)) {
				printRun(dao, runId != null ? runId : latestRunId(dao));
			} else if ("steps".equals(mode)) {
				printSteps(dao, runId != null ? runId : latestRunId(dao));
			} else if ("vars".equals(mode)) {
				printVariables(dao, stepId);
			} else if ("moment".equals(mode)) {
				printMoment(query, dao,
						runId != null ? runId : latestRunId(dao), atMethod,
						whenName, whenValue, showVar);
			} else if ("first-seen".equals(mode)) {
				printFirstSeen(query,
						runId != null ? runId : latestRunId(dao), firstSeen);
			}
		} finally {
			ctx.close();
		}
	}

	private static Long latestRunId(BaseDao dao) {
		DRun latest = dao.findLatest(DRun.class);
		if (latest == null) {
			System.err.println("Database is empty - record a session first.");
			System.exit(1);
		}
		return latest.getId();
	}

	private static void printRuns(DebuggerDao dao) {
		List<DRun> runs = dao.findAll(DRun.class);
		if (runs.isEmpty()) {
			System.out.println("No recorded sessions.");
			return;
		}
		System.out.printf("%-8s %-8s %-8s %-8s %s%n", "run", "events",
				"steps", "methods", "started");
		for (DRun run : runs) {
			System.out.printf("#%-7d %-8d %-8d %-8d %s%n", run.getId(),
					run.getEventCount(),
					dao.findStepsForRun(run.getId()).size(),
					dao.findMethodsForRun(run.getId()).size(),
					run.getAbsoluteStartTimestamp() == null ? "?" : DATE_FORMAT
							.format(new Date(run
									.getAbsoluteStartTimestamp())));
		}
	}

	private static void printRun(DebuggerDao dao, Long runId) {
		List<DStep> steps = dao.findStepsForRun(runId);
		if (steps.isEmpty()) {
			System.out.println("No steps recorded for run #" + runId + ".");
			return;
		}
		List<DMethod> methods = dao.findMethodsForRun(runId);
		System.out.println("Run #" + runId + ": " + steps.size() + " steps, "
				+ methods.size() + " methods");
		for (DMethod method : methods) {
			System.out.println("  method: " + method.getDeclaringTypeName()
					+ "." + method.getName());
		}
		System.out.println("  first step: " + steps.get(0).printShortLine());
		System.out.println("  last step : "
				+ steps.get(steps.size() - 1).printShortLine());
	}

	private static void printSteps(DebuggerDao dao, Long runId) {
		List<DStep> steps = dao.findStepsForRun(runId);
		for (DStep step : steps) {
			System.out.printf("#%-6d %-45s depth=%d  t+%dms%n", step.getId(),
					step.printShortLine(),
					step.getStackFrameDepth() == null ? 0 : step
							.getStackFrameDepth(), step
							.getRelativeTimestamp() == null ? 0 : step
							.getRelativeTimestamp());
		}
	}

	private static void printVariables(DebuggerDao dao, Long stepId) {
		Collection<DVariable> variables = dao.findVariablesForStep(stepId);
		if (variables.isEmpty()) {
			System.out.println("Step #" + stepId + ": no variables recorded.");
			return;
		}
		System.out.println("Step #" + stepId + ":");
		for (DVariable variable : variables) {
			System.out.printf("  %-20s = %-20s (%s, frame %d)%n",
					variable.getName(), variable.getValue(), variable
							.getTypeName(), variable.getFrameDepth() == null ? 0
							: variable.getFrameDepth());
		}
	}

	private static void printMoment(TimeTravelQuery query, DebuggerDao dao,
			Long runId, String methodName, String condName, String condValue,
			String showVar) {
		DStep moment = query.findMoment(runId, methodName, condName,
				condValue);
		if (moment == null) {
			System.out.println("No moment found: " + methodName + " with "
					+ condName + " == " + condValue);
			return;
		}
		System.out.println("Moment: step #" + moment.getId() + " "
				+ moment.printShortLine() + " (depth "
				+ (moment.getStackFrameDepth() == null ? 0 : moment
						.getStackFrameDepth()) + ", t+"
				+ moment.getRelativeTimestamp() + "ms)");
		if (showVar == null) {
			printVariablesForStep(moment.getId(), dao);
			return;
		}
		DVariable variable = query.resolveVariableAtMoment(runId, methodName,
				condName, condValue, showVar);
		if (variable == null) {
			System.out.println(showVar + ": not visible at that moment (and "
					+ "never visible before it).");
			return;
		}
		System.out.println(showVar + " = " + variable.getValue() + " ("
				+ variable.getTypeName() + ", frame "
				+ (variable.getFrameDepth() == null ? 0 : variable
						.getFrameDepth()) + ", step #"
				+ variable.getStep().getId() + ")");
	}

	private static void printFirstSeen(TimeTravelQuery query, Long runId,
			String varName) {
		DStep step = query.findFirstStepWithVariable(runId, varName);
		if (step == null) {
			System.out.println(varName + " was never visible in run #"
					+ runId + ".");
			return;
		}
		DVariable variable = query.findNearestVisibleVariable(runId,
				step.getId(), varName);
		System.out.println(varName + " first visible at step #"
				+ step.getId() + ": " + step.printShortLine());
		if (variable != null) {
			System.out.println("  " + variable.getName() + " = "
					+ variable.getValue() + " (" + variable.getTypeName()
					+ ", frame " + (variable.getFrameDepth() == null ? 0
							: variable.getFrameDepth()) + ")");
		}
	}

	private static void printVariablesForStep(Long stepId, DebuggerDao dao) {
		Collection<DVariable> variables = dao.findVariablesForStep(stepId);
		for (DVariable variable : variables) {
			System.out.printf("  %-20s = %-20s (%s, frame %d)%n",
					variable.getName(), variable.getValue(), variable
							.getTypeName(), variable.getFrameDepth() == null ? 0
							: variable.getFrameDepth());
		}
	}

	private static void printUsage() {
		System.err.println("Usage: QueryMain [-db <database-file>] <mode>\n"
				+ "\nModes:\n"
				+ "  --list-runs                          List all recorded sessions\n"
				+ "  --run <id>                           Summarize one session (default: latest)\n"
				+ "  --steps                              List all steps of the session\n"
				+ "  --vars <stepId>                      Show the variables of one step\n"
				+ "  --at-method <M> --when <v>=<val>     Time-travel query; add --show <v>\n"
				+ "                                      to resolve variable v at that moment\n"
				+ "  --first-seen <var>                   Step where <var> first became visible\n");
	}

}