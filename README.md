# Smartwerkz Debugger (JDI Time-Travel Debugger)

> **Archive notice:** This project is an archive of experiments from 20+ years
> ago. It is not a mature project, is not maintained, and is provided as-is
> for historical reference.

A **time-travel debugger for Java** — records an entire debug session
step-by-step into a relational database, enabling **forward and backward
navigation in time** through the recorded session.

## How It Works

1. **Record** — Attaches as a JDI listener to a target JVM, hooking into
   `StepEvent` at `STEP_MIN`/`STEP_INTO` granularity. Every step snapshots
   **all visible stack frames** (not just the top one), and breakpoints,
   watchpoints, thrown exceptions and monitor contention are recorded too
   (each `DStep` carries an `eventType`: `STEP`, `BREAKPOINT`, `WATCHPOINT`,
   `EXCEPTION` or `MONITOR_CONTENDED`)
2. **Persist** — Every step, method entry, and visible local variable (with
   its stack-frame depth) is persisted as JPA entities via Hibernate to an
   in-memory H2 database
3. **Replay** — Query any point in time: "What were the variables at step
   50?" or "Show all method calls between steps 200–300"

Breakpoints and watchpoints can be registered before recording starts
(`Debugger.addBreakpoint(className, methodName)` /
`Debugger.addWatchpoint(className, fieldName)`). The recording event loop
resumes the target automatically on every hit — recording is fully
headless and non-interactive, and sessions end when the debuggee exits.

Essentially an **event-sourced debugger** — captures the full state delta at
each step rather than relying on transient interactive inspection.

## Architecture

- **JDI** (`com.sun.jdi`) — attaches to the target JVM and listens to debug
  events
- **Spring** — dependency injection and ORM configuration
- **Hibernate + JPA** — persistence of steps, methods, variables, threads,
  classloaders
- **H2 Database** — embedded, in-memory storage for recordings

## History

Developed around **2007** by Mike Haller as a Smartwerkz internal tool.
The concept of recording and replaying debug sessions was forward-thinking
for its era — similar ideas appeared in commercial tools (Chronon,
UndoDB) years later.

After 15+ years in the archive, the project was **revived in December
2026**: the lost Spring configuration was restored, the code was brought
up to date for modern JVMs (JDK 17 / JDI), and the test suite was rebuilt
to run headless and non-interactively. On top of that came event-typed
recording with full stack-frame snapshots, non-interactive
breakpoint/watchpoint/exception/monitor-contention support, a CLI
launcher with file-backed persistence and storage reporting, a plain-JPQL
time-travel query API with a query CLI, and a complete lint/CI setup
(Checkstyle, javadoc doclint, markdownlint, pre-commit hook, GitHub
Actions) — see [CONTRIBUTING.md](CONTRIBUTING.md).

The revival was done with the help of a **local LLM** — `qwen4-35b-a3b`
running on *basalt* (NVIDIA GeForce RTX 5060 Ti, 16 GB VRAM) — driven by
the [pi.dev](https://pi.dev) coding agent, so the experiment could be
revived without any source code leaving the machine.

## Building

Requires **JDK 17+** (not just JRE — the JDI API requires `jdk.jdi` module)
and Maven:

```sh
mvn package
```

## Running

The debugger ships with a CLI launcher (`com.smartwerkz.debugger.Debugger`):

```sh
# Record the bundled TestMain debuggee (debuggee must be on the classpath)
mvn exec:java -Dexec.args="com.smartwerkz.debuggee.TestMain"

# Or against your own program, with an explicit debuggee classpath
mvn exec:java -Dexec.args="-cp /path/to/debuggee-classes com.example.MyProgram"
```

The launcher starts the debuggee as a child JVM, records the whole session
(steps, variables, breakpoints, watchpoints, exceptions, monitor contention)
and prints a summary when the debuggee exits. Note that JDI's launching
connector cannot pass arguments to the debuggee's `main()`.

### Persisting recordings (file-backed database)

By default recordings live in an in-memory H2 database and are gone when the
process exits. With `-db <file>`, recordings persist in a file-backed H2
database (schema is updated, never dropped), so sessions accumulate and stay
queryable across runs:

```sh
mvn exec:java -Dexec.args="-db recordings/my-session.h2 com.smartwerkz.debuggee.TestMain"
```

After each session the launcher reports the storage used, e.g.:

```text
Session recorded: run #1
  events : 327
  steps  : 68
  methods: 5
  storage: 104.0 KB in 1 file(s) (recordings/my-session.h2.mv.db)
```

A toy session like `TestMain` (~70 steps) costs roughly **100 KB**; expect
more for real programs (one row per step plus one per visible variable per
stack frame).

## Querying a Recording

The `TimeTravelQuery` bean (plain JPQL through the DAO - no custom DSL)
formalizes the typical time-travel questions:

```java
TimeTravelQuery query = (TimeTravelQuery) ctx.getBean("timeTravelQuery");

// "At the moment doAnotherThing ran with i == 2, what was x?"
DStep moment = query.findMoment(runId, "doAnotherThing", "i", "2");
DVariable x = query.resolveVariableAtMoment(runId,
        "doAnotherThing", "i", "2", "x");   // -> "2", caller frame

// "Was foo initialized at that moment?" -> null: not visible yet
DVariable foo = query.resolveVariableAtMoment(runId,
        "doAnotherThing", "i", "2", "foo");

// "When did foo first become visible?"
DStep fooFirst = query.findFirstStepWithVariable(runId, "foo");
```

`TimeTravelQueryTest` runs exactly these questions against a recorded
`TestMain` session.

### Query CLI

`QueryMain` wraps the same API for ad-hoc use against a saved database:

```sh
java -cp target/classes:$(cat cp.txt) com.smartwerkz.debugger.query.QueryMain \
    -db recordings/my-session.h2 --list-runs
java -cp ... com.smartwerkz.debugger.query.QueryMain \
    -db recordings/my-session.h2 --run 1 \
    --at-method doAnotherThing --when i=2 --show x
# Moment: step #129 TestMain.doAnotherThing.28
#   (depth 3, t+9423ms)
# x = 2 (int, frame 1, step #129)
```

Modes: `--list-runs`, `--run <id>`, `--steps`, `--vars <stepId>`,
`--at-method <M> --when <v>=<val> [--show <v>]`, `--first-seen <var>`.
Without `--run <id>`, the latest recorded session is queried.

## Contributing

See [CONTRIBUTING.md](CONTRIBUTING.md) for development setup, building and
testing, code style, linting, the pre-commit hook, CI, and how to fork and
open pull requests.

## Limitations

- The `jdk.jdi` module requires `--add-exports` flags on Java 9+ (handled
  automatically by the Maven build)
- Must run with a JDK (not just a JRE) because JDI is part of the
  `jdk.jdi` module
- JDI's launching connector cannot pass command line arguments to the
  debuggee's `main()`

## License

Apache License 2.0 — see [LICENSE](LICENSE).
