package org.codirex.asm.domain.javaassist;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

/**
 * Writes the types of a class file the way they are written in a source file: simple names, with the
 * imports the file still needs collected on the side.
 */
final class TypeWriter {

  private final String packageName;
  private final Map<String, String> imported;
  private final Set<String> wildcards;
  private final Set<String> needed = new TreeSet<>();

  /**
   * @param packageName the package of the file; "" for none
   * @param imported what the file imports one by one, simple name to full name
   * @param wildcards the packages the file imports with {@code .*}
   */
  TypeWriter(String packageName, Map<String, String> imported, Set<String> wildcards) {
    this.packageName = packageName;
    this.imported = imported;
    this.wildcards = wildcards;
  }

  /** The full names that must be imported for what was written so far. */
  Set<String> neededImports() {
    return needed;
  }

  /** {@code android/os/Bundle} becomes {@code Bundle}; {@code a/B$C} becomes {@code B.C}. */
  String className(String internal) {
    int slash = internal.lastIndexOf('/');
    String pkg = slash < 0 ? "" : internal.substring(0, slash).replace('/', '.');
    String simple = slash < 0 ? internal : internal.substring(slash + 1);
    String chain = simple.replace('$', '.');
    int dollar = simple.indexOf('$');
    String top = dollar < 0 ? simple : simple.substring(0, dollar);
    if (pkg.isEmpty() || pkg.equals("java.lang") || pkg.equals(packageName)) {
      return chain;
    }
    String full = pkg + "." + top;
    String existing = imported.get(top);
    if (full.equals(existing) || wildcards.contains(pkg)) {
      return chain;
    }
    if (existing != null) {
      return pkg + "." + chain; // Another class of that name is imported: write it in full.
    }
    needed.add(full);
    return chain;
  }

  /** The parameter types of a method descriptor, written as source. */
  List<String> parameters(String descriptor) {
    Reader r = new Reader(descriptor, null);
    r.expect('(');
    List<String> out = new ArrayList<>();
    while (r.peek() != ')') {
      out.add(r.type());
    }
    return out;
  }

  /** The return type of a method descriptor. */
  String returns(String descriptor) {
    Reader r = new Reader(descriptor, null);
    r.i = descriptor.indexOf(')') + 1;
    return r.type();
  }

  /**
   * The parameter types of a generic method signature with the type variables replaced; null if one
   * cannot be replaced (a variable of the method itself, or of a class that is not known).
   */
  List<String> parameters(String signature, Map<String, String> variables) {
    Reader r = new Reader(signature, variables);
    if (r.peek() == '<') {
      return null;
    }
    r.expect('(');
    List<String> out = new ArrayList<>();
    while (r.peek() != ')') {
      out.add(r.type());
    }
    return r.failed ? null : out;
  }

  /** The return type of a generic method signature, or null as for {@link #parameters(String, Map)}. */
  String returns(String signature, Map<String, String> variables) {
    Reader r = new Reader(signature, variables);
    if (r.peek() == '<') {
      return null;
    }
    r.i = signature.indexOf(')') + 1;
    String type = r.type();
    return r.failed ? null : type;
  }

  /** The names of the type parameters of a class signature, in order. */
  static List<String> typeParameters(String signature) {
    List<String> names = new ArrayList<>();
    if (signature == null || !signature.startsWith("<")) {
      return names;
    }
    TypeWriter none = new TypeWriter("", new java.util.HashMap<String, String>(), new java.util.HashSet<String>());
    Reader r = none.new Reader(signature, null);
    r.i = 1;
    while (r.peek() != '>') {
      int colon = signature.indexOf(':', r.i);
      names.add(signature.substring(r.i, colon));
      r.i = colon;
      while (r.peek() == ':') {
        r.i++;
        if (r.peek() != ':') {
          r.skipType();
        }
      }
    }
    return names;
  }

  private final class Reader {
    private final String s;
    private final Map<String, String> variables;
    private int i;
    private boolean failed;

    Reader(String s, Map<String, String> variables) {
      this.s = s;
      this.variables = variables;
    }

    char peek() {
      return i < s.length() ? s.charAt(i) : '\0';
    }

    void expect(char c) {
      if (peek() == c) {
        i++;
      } else {
        failed = true;
      }
    }

    String type() {
      char c = peek();
      i++;
      switch (c) {
        case 'B':
          return "byte";
        case 'C':
          return "char";
        case 'D':
          return "double";
        case 'F':
          return "float";
        case 'I':
          return "int";
        case 'J':
          return "long";
        case 'S':
          return "short";
        case 'Z':
          return "boolean";
        case 'V':
          return "void";
        case '[':
          return type() + "[]";
        case 'T':
          {
            int end = s.indexOf(';', i);
            String name = s.substring(i, end);
            i = end + 1;
            String replacement = variables == null ? null : variables.get(name);
            if (replacement == null) {
              failed = true;
              return "Object";
            }
            return replacement;
          }
        case 'L':
          {
            StringBuilder internal = new StringBuilder();
            String arguments = "";
            while (true) {
              char d = peek();
              if (d == ';') {
                i++;
                break;
              }
              if (d == '<') {
                arguments = typeArguments();
              } else if (d == '.') {
                i++;
                internal.append('$');
                arguments = "";
              } else if (d == '\0') {
                failed = true;
                break;
              } else {
                internal.append(d);
                i++;
              }
            }
            return className(internal.toString()) + arguments;
          }
        default:
          failed = true;
          return "Object";
      }
    }

    private String typeArguments() {
      i++; // <
      List<String> parts = new ArrayList<>();
      while (peek() != '>' && peek() != '\0') {
        char c = peek();
        if (c == '*') {
          i++;
          parts.add("?");
        } else if (c == '+') {
          i++;
          parts.add("? extends " + type());
        } else if (c == '-') {
          i++;
          parts.add("? super " + type());
        } else {
          parts.add(type());
        }
      }
      i++; // >
      return "<" + String.join(", ", parts) + ">";
    }

    void skipType() {
      char c = peek();
      i++;
      if (c == '[') {
        skipType();
      } else if (c == 'T') {
        i = s.indexOf(';', i) + 1;
      } else if (c == 'L') {
        while (peek() != ';' && peek() != '\0') {
          if (peek() == '<') {
            i++;
            while (peek() != '>' && peek() != '\0') {
              if (peek() == '*') {
                i++;
              } else {
                if (peek() == '+' || peek() == '-') {
                  i++;
                }
                skipType();
              }
            }
            i++;
          } else {
            i++;
          }
        }
        i++;
      }
    }
  }
}
