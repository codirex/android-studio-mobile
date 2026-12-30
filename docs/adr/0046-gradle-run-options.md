# ADR-0046: Gradle runs follow the settings of the app

Status: Accepted

## Context
The Build settings page stored the JDK, the daemon, parallel projects, offline mode and the heap,
but nothing applied them: every build ran the same way.

## Decision
The UI builds the options of a run from the settings (`GradleRunOptions.of`, in `terminal:protocol`
so both processes share it) and hands them to `ITerminalService.runGradleWithOptions`. The service
accepts only options that `GradleRunOptions.isAllowed` knows: a fixed set of Gradle flags, one
`-Dorg.gradle.jvmargs=` value made of safe characters, and two instructions to the launcher,
`asm.jdk=NN` (JAVA_HOME of that installed JDK) and `asm.wrapper=off` (use the installed Gradle).
A setting can therefore never become an arbitrary command line. The extra JVM arguments the person
types are filtered to words that start with a dash and use letters, digits and `= : . , _ / + -`.
`runGradle` stays and means no options.

## Consequences
- Builds from the Build screen and the Gradle sync follow the settings.
- A new setting that changes a run is one more allowed option, with a test.
- The terminal shell is unchanged: `JAVA_HOME` there still follows ADR-0043.
