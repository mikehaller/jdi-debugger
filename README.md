# Smartwerkz Debugger (JDI Time-Travel Debugger)

> **Archive notice:** This project is an archive of experiments from 20+ years
> ago. It is not a mature project, is not maintained, and is provided as-is
> for historical reference.
>
> **Legal notice:** This project is **not legally cleared for open-sourcing**.
> Any license file in this repository is historical and does not grant rights
> of reuse.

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

## Linting

- **Java**: Checkstyle — `mvn checkstyle:check`
  (config: `config/checkstyle/checkstyle.xml`)
- **Javadoc**: doclint via `mvn javadoc:javadoc` — validates javadoc
  syntax/references/HTML without demanding javadoc on every element
- **Markdown**: [markdownlint-cli2](https://github.com/DavidAnson/markdownlint-cli2)
  — `markdownlint-cli2 "*.md"`

The same checks run on every pull request via
`.github/workflows/lint.yml`.

### Pre-commit hook

Enable once per clone:

```sh
git config core.hooksPath .githooks
```

`.githooks/pre-commit` then runs only the checks relevant to the staged
files (Java changes → checkstyle + javadoc lint; markdown changes →
markdownlint-cli2). It expects Maven/JDK on `PATH` (or installed under
`~/tools/`) and `markdownlint-cli2` available (via `npm install -g
markdownlint-cli2` or `npx`).

## Limitations

- The `jdk.jdi` module requires `--add-exports` flags on Java 9+ (handled
  automatically by the Maven build)
- Must run with a JDK (not just JRE) because JDI is part of `tools.jar` /
  `jdk.jdi` module
- The test suite runs headless and non-interactively: `JvmDiTest` launches
  `com.smartwerkz.debuggee.TestMain` as a debuggee child JVM, records the
  full session, and the test ends when the debuggee exits (with a JUnit
  timeout as a safety net). `AdvancedFeaturesTest` records
  `com.smartwerkz.debuggee.AdvancedTestMain`, which exercises breakpoints,
  watchpoints, a thrown exception and monitor contention — again fully
  automated, with the event loop resuming the target on its own.
  `PersistenceTest` covers the DAO layer against an in-memory HSQLDB.

## License

Apache License 2.0 — see [LICENSE](LICENSE).
