# ADR-0039: Override completion from the class files

Status: Accepted

## Context

In a class body, `onSta|` should offer a whole `@Override protected void onStart() { super.onStart(); }`
with the right parameters and imports. The language server's own proposal depends on it resolving the
Android classes and on parameter names, which `android.jar` does not have, so it fell short on device.

## Decision

- `domain:javaassist` reads class files (`ClassFile`, no dependency) from the libraries of the module
  (`JarClasspath`, the `lib` entries of the `.classpath` the Gradle sync writes, ADR-0037).
- `OverrideCompleter` finds the class around the caret with a brace scan that ignores comments and
  strings (a named class, an interface, an enum or an anonymous `new X() {`), requires that only a
  name, or `@Override` before it, is on the line, resolves the super types through imports, the
  package and `java.lang`, and walks them breadth first for methods that can be overridden (not
  static, final, private, package-private, bridge or synthetic) and are not already declared.
- Generics: the type arguments of the `extends`/`implements` clause replace the variables of the
  direct super types; anything else falls back to the erased signature.
- Parameter names come from a table of the usual Android ones, else from the type.
- The text has `@Override` (unless typed), the right access, `throws`, a `super` call (none for
  abstract and interface methods; those get a default `return`) and the caret on the body line. A
  needed import goes in as an additional edit after the last import.
- `OverrideSupport` (feature:editor) puts these proposals before the server's and drops the server's
  override proposals for the same names.

## Consequences

- Works before the language server is ready, but needs a sync for the libraries.
- Annotations on parameters (`@NonNull`) are not copied; types of a class declared in the same file
  are not resolved as super types.
