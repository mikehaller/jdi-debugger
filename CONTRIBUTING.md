# Contributing

Thanks for your interest in the Smartwerkz Debugger! This project is a
revived archive of 2007-era experiments, so realistic expectations apply:
the goal is a working, well-tested, documented time-travel debugger — not
feature parity with commercial tools.

Please use the [issue tracker](https://github.com/mikehaller/jdi-debugger/issues)
for bugs, feature requests and discussion. For anything substantial, open
(or comment on) an issue before starting large changes.

## Development setup

- **JDK 17+** — a full JDK, not just a JRE: the JDI API lives in the
  `jdk.jdi` module
- **Maven 3.6+**
- **Node.js** (optional) — only needed for the markdown lint

Clone and verify:

```sh
git clone https://github.com/<you>/jdi-debugger.git
cd jdi-debugger
mvn verify
```

## Building and testing

```sh
mvn package   # compile + tests
mvn verify    # same, plus the full lifecycle
```

The test suite runs **headless and non-interactively**: it launches the
bundled debuggees (`TestMain`, `AdvancedTestMain`) as child JVMs via JDI,
records full sessions and asserts against the persisted data. Every test
that launches a debuggee carries a JUnit timeout as a hang safety net —
keep that property when adding tests. The event loop resumes the debuggee
automatically on every breakpoint/watchpoint/exception hit; never introduce
anything that waits for user input.

Useful commands:

```sh
# record a session of the bundled debuggee
mvn exec:java -Dexec.args="com.smartwerkz.debuggee.TestMain"

# persist the recording in a file-backed database
mvn exec:java -Dexec.args="-db session.h2 com.smartwerkz.debuggee.TestMain"

# query it back
mvn -q dependency:build-classpath -Dmdep.outputFile=cp.txt
java -cp "target/classes:$(cat cp.txt)" \
    com.smartwerkz.debugger.query.QueryMain -db session.h2 --list-runs
```

## Code style

- **Tabs** for indentation (the historical style of this codebase)
- Keep lines under **120 characters**
- Javadoc is not demanded on every element, but javadoc that exists must
  pass lint: first sentence ends with a period, valid HTML (`<` escaped or
  wrapped in `{@code ...}`), no empty `@param`/`@return` descriptions

## Linting

| What | Tool | Command |
| --- | --- | --- |
| Java | Checkstyle | `mvn checkstyle:check` |
| Javadoc | doclint via the javadoc tool | `mvn javadoc:javadoc` |
| Markdown | [markdownlint-cli2](https://github.com/DavidAnson/markdownlint-cli2) | `markdownlint-cli2 "*.md"` |

The Checkstyle config lives in `config/checkstyle/checkstyle.xml`.

## Pre-commit hook

Enable once per clone:

```sh
git config core.hooksPath .githooks
```

`.githooks/pre-commit` then runs only the checks relevant to the staged
files (Java changes → checkstyle + javadoc lint; markdown changes →
markdownlint-cli2). It expects Maven/JDK on `PATH` (or installed under
`~/tools/`) and `markdownlint-cli2` available (via
`npm install -g markdownlint-cli2`, or it falls back to `npx`).

## CI

GitHub Actions runs on every pull request and push to `main`:

- `build.yml` — `mvn verify` (full test suite)
- `lint.yml` — checkstyle, javadoc doclint, markdownlint

Please make sure both are green before requesting review.

## Forking and pull requests

1. **Fork** the repository and clone your fork.
2. **Branch** from `main`: `git checkout -b my-change`.
3. **Set up the pre-commit hook** (see above) so violations are caught
   before they become commits.
4. **Make your change**, keeping the suite green: `mvn verify` plus the
   lint commands if you touched Java or markdown.
5. **Commit** with a clear message explaining *why*, not just *what*.
6. **Push** to your fork and **open a pull request** against `main`.

Pull request tips:

- One logical change per PR; keep diffs reviewable.
- New behavior needs a test — the existing tests (`JvmDiTest`,
  `AdvancedFeaturesTest`, `TimeTravelQueryTest`, `FilePersistenceTest`,
  `QueryMainTest`) show the established patterns.
- Update the README when user-visible behavior changes; update this file
  when developer workflow changes.
- The CI checks above run automatically on your PR.

## License

By contributing, you agree that your contributions will be licensed under
the [Apache License 2.0](LICENSE).
