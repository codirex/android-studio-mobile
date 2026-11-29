package org.codirex.asm.domain.xmlassist;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Proposes what fits at the caret of an Android layout file: view tags, {@code android:}
 * attributes of the tag (by its class and by the layout it is in) and the values of an attribute,
 * including {@code @type/name} references to the resources of the project. It knows the framework
 * (attrs.xml), the project's own resources and, once the module is synced, the {@code app:}
 * attributes and the views of its libraries (ADR-0038).
 */
public final class AndroidXmlCompleter {

  private static final List<String> REFERENCES =
      Arrays.asList(
          "@string/", "@color/", "@drawable/", "@dimen/", "@id/", "@+id/", "@style/", "@layout/");

  /** One proposal, with the number of characters before the caret that it replaces. */
  public static final class Proposal {
    private final String label;
    private final String detail;
    private final String insertText;
    private final int replaceLength;

    Proposal(String label, String detail, String insertText, int replaceLength) {
      this.label = Objects.requireNonNull(label);
      this.detail = Objects.requireNonNull(detail);
      this.insertText = Objects.requireNonNull(insertText);
      this.replaceLength = replaceLength;
    }

    public String label() {
      return label;
    }

    /** The formats of an attribute, or the attribute a value belongs to. */
    public String detail() {
      return detail;
    }

    public String insertText() {
      return insertText;
    }

    /** How many characters before the caret the insert text replaces. */
    public int replaceLength() {
      return replaceLength;
    }
  }

  private final AttrCatalog catalog;
  private final ResourceIndex resources;
  private final LibraryIndex libraries;
  private final ResourceIndex framework;

  public AndroidXmlCompleter(AttrCatalog catalog) {
    this(catalog, ResourceIndex.empty());
  }

  public AndroidXmlCompleter(AttrCatalog catalog, ResourceIndex resources) {
    this(catalog, resources, LibraryIndex.empty());
  }

  public AndroidXmlCompleter(
      AttrCatalog catalog, ResourceIndex resources, LibraryIndex libraries) {
    this(catalog, resources, libraries, ResourceIndex.empty());
  }

  /** @param framework the public resources of the platform, for {@code @android:} and {@code ?android:} */
  public AndroidXmlCompleter(
      AttrCatalog catalog, ResourceIndex resources, LibraryIndex libraries, ResourceIndex framework) {
    this.framework = Objects.requireNonNull(framework, "framework");
    this.catalog = Objects.requireNonNull(catalog, "catalog");
    this.resources = Objects.requireNonNull(resources, "resources");
    this.libraries = Objects.requireNonNull(libraries, "libraries");
  }

  /** Whether a project file is a layout or a values file, where this completion applies. */
  public static boolean appliesTo(String relativePath) {
    String path = "/" + relativePath.replace('\\', '/');
    return folderIs(relativePath, "layout")
        || folderIs(relativePath, "values")
        || folderIs(relativePath, "menu")
        || folderIs(relativePath, "navigation")
        || folderIs(relativePath, "drawable")
        || folderIs(relativePath, "mipmap")
        || path.endsWith("/AndroidManifest.xml");
  }

  /** Whether the file is in a resource folder of a kind ({@code layout}, {@code layout-land}...). */
  static boolean folderIs(String relativePath, String kind) {
    String path = "/" + relativePath.replace('\\', '/');
    int res = path.indexOf("/res/" + kind);
    if (res < 0 || !path.endsWith(".xml")) {
      return false;
    }
    int start = res + 5;
    int slash = path.indexOf('/', start);
    if (slash < 0) {
      return false;
    }
    String folder = path.substring(start, slash);
    return folder.equals(kind) || folder.startsWith(kind + "-");
  }

  /** The character index of a position (zero based line and column) in a text. */
  public static int offsetOf(String text, int line, int column) {
    int offset = 0;
    for (int i = 0; i < line; i++) {
      int newline = text.indexOf('\n', offset);
      if (newline < 0) {
        return text.length();
      }
      offset = newline + 1;
    }
    return Math.min(offset + column, text.length());
  }

  /** The proposals at {@code offset} of {@code text}; empty where nothing fits. */
  public List<Proposal> complete(String text, int offset) {
    XmlContext context = XmlContext.at(text, offset);
    if (isValuesFile(text)) {
      return values(text, offset, context);
    }
    ResourceProfile profile = ResourceProfile.of(text);
    switch (context.kind()) {
      case TAG_NAME:
        return profile == ResourceProfile.LAYOUT ? tags(context) : profileTags(context, profile);
      case ATTRIBUTE_NAME:
        return attributeNames(context, profile);
      case ATTRIBUTE_VALUE:
        return attributeValues(context, profile);
      default:
        return Collections.emptyList();
    }
  }

  private List<Proposal> profileTags(XmlContext context, ResourceProfile profile) {
    List<Proposal> out = new ArrayList<>();
    String typed = context.prefix();
    for (String tag : profile.tags(context.parent())) {
      if (matches(tag, typed)) {
        out.add(new Proposal(tag, "element", tag, typed.length()));
      }
    }
    return out;
  }

  private static boolean matches(String candidate, String typed) {
    return typed.isEmpty()
        || candidate.toLowerCase(Locale.ROOT).contains(typed.toLowerCase(Locale.ROOT));
  }

  private List<Proposal> tags(XmlContext context) {
    List<Proposal> out = new ArrayList<>();
    String typed = context.prefix();
    if (typed.indexOf('.') < 0) {
      for (String tag : ViewClasses.knownTags()) {
        if (matches(tag, typed)) {
          out.add(new Proposal(tag, "view", tag, typed.length()));
        }
      }
    }
    for (String view : libraries.views()) {
      int dot = view.lastIndexOf('.');
      String simple = view.substring(dot + 1);
      boolean fits =
          typed.indexOf('.') >= 0
              ? view.toLowerCase(Locale.ROOT).contains(typed.toLowerCase(Locale.ROOT))
              : matches(simple, typed);
      if (fits) {
        out.add(new Proposal(simple, view.substring(0, Math.max(dot, 0)), view, typed.length()));
      }
    }
    return out;
  }

  private static String simpleName(String tag) {
    return tag.substring(tag.lastIndexOf('.') + 1);
  }

  /** The framework tag that a tag stands for: itself, or what a view of a library or the project extends. */
  private String baseOf(String tag) {
    if (tag == null) {
      return null;
    }
    String base = libraries.frameworkBase(simpleName(tag));
    return base != null ? base : tag;
  }

  private List<AttrDef> attributesOf(XmlContext context, ResourceProfile profile) {
    if (profile != ResourceProfile.LAYOUT) {
      List<AttrDef> defs = new ArrayList<>(catalog.attributes(profile.frameworkStyleables(context.tag(), context.parent())));
      if (profile == ResourceProfile.NAVIGATION) {
        defs.add(tool("id", "reference"));
        defs.add(tool("name", "string"));
        defs.add(tool("label", "string"));
      }
      return defs;
    }
    List<String> styleables = new ArrayList<>(ViewClasses.chain(baseOf(context.tag())));
    styleables.addAll(ViewClasses.layoutStyleables(baseOf(context.parent())));
    return catalog.attributes(styleables);
  }

  /** Attributes that only the tools namespace has (design-time, ignored when the app runs). */
  private static final List<AttrDef> TOOLS_ONLY =
      Arrays.asList(
          tool("context", "string"),
          tool("ignore", "string"),
          tool("targetApi", "string"),
          tool("listitem", "reference"),
          tool("layout", "reference"),
          tool("showIn", "reference"),
          tool("itemCount", "integer"),
          tool("menu", "string"),
          tool("viewBindingIgnore", "boolean"),
          tool("openDrawer", "string"),
          tool("parentTag", "string"));

  private static AttrDef tool(String name, String format) {
    return new AttrDef(name, Arrays.asList(format), Collections.<String>emptyList());
  }

  private List<AttrDef> toolsAttributesOf(XmlContext context, ResourceProfile profile) {
    List<AttrDef> out = new ArrayList<>(attributesOf(context, profile));
    if (profile == ResourceProfile.MANIFEST) {
      out.add(tool("node", "string"));
      out.add(tool("replace", "string"));
      out.add(tool("remove", "string"));
      out.add(tool("overrideLibrary", "string"));
      out.add(tool("selector", "string"));
    }
    out.addAll(TOOLS_ONLY);
    return out;
  }

  /**
   * The styleables of the libraries that a tag takes: its own (by its simple name), the AppCompat
   * and Material versions of a framework widget, the layout parameters of the parent.
   */
  private List<AttrDef> libraryAttributesOf(XmlContext context, ResourceProfile profile) {
    AttrCatalog libs = libraries.attributes();
    if (libs.isEmpty()) {
      return Collections.emptyList();
    }
    if (profile != ResourceProfile.LAYOUT) {
      return libs.attributes(profile.libraryStyleables(context.tag(), context.parent()));
    }
    List<String> names = new ArrayList<>();
    for (String own : libraries.chainOf(simpleName(context.tag()))) {
      names.add(own);
      if (!libs.hasStyleable(own)) {
        names.add(own + "_Layout");
      }
    }
    for (String cls : ViewClasses.chain(baseOf(context.tag()))) {
      names.add(cls);
      names.add("AppCompat" + cls);
      names.add("Material" + cls);
    }
    if (context.parent() != null) {
      for (String own : libraries.chainOf(simpleName(context.parent()))) {
        names.add(own + "_Layout");
      }
      for (String cls : ViewClasses.chain(baseOf(context.parent()))) {
        names.add(cls + "_Layout");
      }
    }
    return libs.attributes(names);
  }

  private List<Proposal> attributeNames(XmlContext context, ResourceProfile profile) {
    List<Proposal> out = new ArrayList<>();
    String prefix = context.prefix();
    boolean framework = true;
    boolean library = true;
    boolean tools = false;
    String typed = prefix;
    int colon = prefix.indexOf(':');
    if (colon >= 0) {
      framework = prefix.startsWith("android:");
      library = prefix.startsWith("app:");
      tools = prefix.startsWith("tools:");
      if (!framework && !library && !tools) {
        return out;
      }
      typed = prefix.substring(colon + 1);
    }
    if (tools) {
      add(out, toolsAttributesOf(context, profile), "tools:", context, prefix, typed);
    }
    if (framework) {
      add(out, attributesOf(context, profile), "android:", context, prefix, typed);
    }
    if (library) {
      add(out, libraryAttributesOf(context, profile), "app:", context, prefix, typed);
    }
    return out;
  }

  private void add(
      List<Proposal> out,
      List<AttrDef> defs,
      String namespace,
      XmlContext context,
      String prefix,
      String typed) {
    for (AttrDef def : defs) {
      String full = namespace + def.name();
      if (context.existing().contains(full)
          || !(matches(def.name(), typed) || full.startsWith(prefix))) {
        continue;
      }
      out.add(new Proposal(full, join(def.formats()), full + "=\"\"", prefix.length()));
    }
  }

  private List<Proposal> attributeValues(XmlContext context, ResourceProfile profile) {
    List<Proposal> out = new ArrayList<>();
    String attribute = context.attribute();
    boolean app = attribute.startsWith("app:");
    boolean tools = attribute.startsWith("tools:");
    if (!attribute.startsWith("android:") && !app && !tools) {
      return out;
    }
    String name = attribute.substring(attribute.indexOf(':') + 1);
    AttrDef def = null;
    for (AttrDef candidate :
        app
            ? libraryAttributesOf(context, profile)
            : tools ? toolsAttributesOf(context, profile) : attributesOf(context, profile)) {
      if (candidate.name().equals(name)) {
        def = candidate;
        break;
      }
    }
    if (profile == ResourceProfile.MANIFEST && attribute.equals("android:name")) {
      String typed = context.prefix().toLowerCase(Locale.ROOT);
      for (String fixed : ResourceProfile.manifestNames(context.tag())) {
        if (fixed.toLowerCase(Locale.ROOT).contains(typed)) {
          out.add(value(fixed, context.tag(), context.quoted(), context.prefix().length()));
        }
      }
      if (!out.isEmpty()) {
        return out;
      }
    }
    if (def == null) {
      return out;
    }
    return valuesOf(def, name, context.prefix(), context.quoted());
  }

  /** The values an attribute takes after {@code typed}: its enums and flags, booleans, references. */
  private List<Proposal> valuesOf(AttrDef def, String name, String typed, boolean quoted) {
    List<Proposal> out = new ArrayList<>();
    int bar = typed.lastIndexOf('|');
    boolean flag = def.formats().contains("flag");
    String token = bar >= 0 && flag ? typed.substring(bar + 1) : typed;
    List<String> options = new ArrayList<>(def.values());
    if (def.formats().contains("boolean")) {
      options.add("true");
      options.add("false");
    }
    for (String option : options) {
      if (option.toLowerCase(Locale.ROOT).startsWith(token.toLowerCase(Locale.ROOT))) {
        out.add(value(option, name, quoted, token.length()));
      }
    }
    boolean accepts =
        def.formats().contains("reference")
            || def.formats().contains("color")
            || def.formats().contains("string")
            || def.formats().contains("dimension");
    boolean themed =
        !token.isEmpty()
            && (def.formats().contains("integer")
                || def.formats().contains("boolean")
                || def.formats().contains("float")
                || def.formats().contains("fraction"));
    if (!flag
        && (accepts || themed)
        && (token.isEmpty() || token.startsWith("@") || token.startsWith("?"))) {
      references(token, name, quoted, out);
    }
    return out;
  }

  private static Proposal value(String text, String attribute, boolean quoted, int replace) {
    return new Proposal(text, attribute, quoted ? text : "\"" + text + "\"", replace);
  }

  /**
   * {@code @type/} and {@code ?attr/} roots before the slash, the names after it: those of the
   * project and its libraries, and for {@code @android:} and {@code ?android:} those of the platform.
   */
  private void references(String token, String attribute, boolean quoted, List<Proposal> out) {
    boolean theme = token.startsWith("?");
    String lower = token.toLowerCase(Locale.ROOT);
    int slash = token.indexOf('/');
    if (slash < 0) {
      Set<String> roots = new LinkedHashSet<>();
      if (!theme) {
        roots.addAll(REFERENCES);
        for (String type : resources.types()) {
          roots.add("@" + type + "/");
        }
        for (String type : libraries.resources().types()) {
          roots.add("@" + type + "/");
        }
        for (String type : framework.types()) {
          roots.add("@android:" + type + "/");
        }
      }
      roots.add("?attr/");
      roots.add("?android:attr/");
      for (String root : roots) {
        if (root.toLowerCase(Locale.ROOT).startsWith(lower)) {
          out.add(value(root, attribute, quoted, token.length()));
        }
      }
      if (lower.startsWith("?android:") && !lower.startsWith("?android:attr/")) {
        String typed = lower.substring("?android:".length());
        for (String name : framework.names("attr")) {
          if (name.toLowerCase(Locale.ROOT).startsWith(typed)) {
            out.add(value("?android:" + name, "attr", quoted, token.length()));
          }
        }
      }
      return;
    }
    String head = token.substring(0, slash + 1);
    String type = token.substring(token.startsWith("@+") ? 2 : 1, slash);
    Set<String> names;
    if (type.startsWith("android:")) {
      names = framework.names(type.substring("android:".length()));
    } else if (type.indexOf(':') >= 0) {
      return;
    } else {
      names = new TreeSet<>(resources.names(type));
      names.addAll(libraries.resources().names(type));
    }
    String typed = token.substring(slash + 1).toLowerCase(Locale.ROOT);
    for (String resource : names) {
      if (resource.toLowerCase(Locale.ROOT).startsWith(typed)) {
        out.add(value(head + resource, type, quoted, token.length()));
      }
    }
  }

  private static final Pattern ROOT = Pattern.compile("<([A-Za-z][\\w.-]*)");
  private static final Pattern ITEM_NAME = Pattern.compile("\\bname\\s*=\\s*[\"']([^\"']*)[\"']");

  private static final List<String> VALUE_TAGS =
      Arrays.asList(
          "style", "color", "string", "dimen", "bool", "integer", "string-array", "integer-array",
          "array", "plurals", "attr", "declare-styleable", "drawable", "item", "id", "public");

  /** Whether the text is a values file: its root element is {@code resources}. */
  private static boolean isValuesFile(String text) {
    Matcher m = ROOT.matcher(text);
    while (m.find()) {
      int start = m.start();
      if (text.startsWith("<!", start) || text.startsWith("<?", start)) {
        continue;
      }
      return m.group(1).equals("resources");
    }
    return false;
  }

  /** Completion in res/values: style parents, the names and values of theme items, tags. */
  private List<Proposal> values(String text, int offset, XmlContext context) {
    switch (context.kind()) {
      case TAG_NAME:
        {
          List<Proposal> out = new ArrayList<>();
          String typed = context.prefix();
          String parent = context.parent();
          List<String> tags =
              parent == null
                  ? Arrays.asList("resources")
                  : parent.equals("style")
                      ? Arrays.asList("item")
                      : parent.equals("declare-styleable")
                          ? Arrays.asList("attr")
                          : VALUE_TAGS;
          for (String tag : tags) {
            if (matches(tag, typed)) {
              out.add(new Proposal(tag, "resource", tag, typed.length()));
            }
          }
          return out;
        }
      case ATTRIBUTE_NAME:
        {
          List<Proposal> out = new ArrayList<>();
          String tag = context.tag();
          List<String> names =
              "style".equals(tag)
                  ? Arrays.asList("name", "parent")
                  : "item".equals(tag) ? Arrays.asList("name", "type", "format") : Arrays.asList("name", "format");
          for (String attr : names) {
            if (!context.existing().contains(attr) && matches(attr, context.prefix())) {
              out.add(new Proposal(attr, tag, attr + "=\"\"", context.prefix().length()));
            }
          }
          return out;
        }
      case ATTRIBUTE_VALUE:
        return valuesAttribute(context);
      default:
        return itemText(text, offset);
    }
  }

  private List<Proposal> valuesAttribute(XmlContext context) {
    List<Proposal> out = new ArrayList<>();
    String tag = context.tag();
    String typed = context.prefix();
    boolean quoted = context.quoted();
    if ("style".equals(tag) && "parent".equals(context.attribute())) {
      if (typed.startsWith("@")) {
        references(typed.startsWith("@style/") ? typed : "@style/", "parent", quoted, out);
        return out;
      }
      Set<String> names = new TreeSet<>(resources.names("style"));
      names.addAll(libraries.resources().names("style"));
      for (String name : framework.names("style")) {
        names.add("android:" + name.replace('_', '.'));
      }
      for (String name : names) {
        if (name.toLowerCase(Locale.ROOT).startsWith(typed.toLowerCase(Locale.ROOT))) {
          out.add(value(name, "parent", quoted, typed.length()));
        }
      }
      return out;
    }
    if ("item".equals(tag) && "name".equals(context.attribute()) && "style".equals(context.parent())) {
      String lower = typed.toLowerCase(Locale.ROOT);
      boolean android = lower.startsWith("android:");
      boolean plain = !android && lower.indexOf(':') < 0;
      if (android || plain) {
        for (AttrDef def : catalog.all()) {
          String full = "android:" + def.name();
          if (full.toLowerCase(Locale.ROOT).startsWith(lower)
              || (plain && def.name().toLowerCase(Locale.ROOT).startsWith(lower))) {
            out.add(value(full, join(def.formats()), quoted, typed.length()));
          }
        }
      }
      if (plain) {
        Set<String> seen = new TreeSet<>();
        for (AttrDef def : libraries.attributes().all()) {
          if (def.name().toLowerCase(Locale.ROOT).startsWith(lower) && seen.add(def.name())) {
            out.add(value(def.name(), join(def.formats()), quoted, typed.length()));
          }
        }
        Set<String> own = new TreeSet<>(resources.names("attr"));
        own.addAll(libraries.resources().names("attr"));
        for (String name : own) {
          if (name.toLowerCase(Locale.ROOT).startsWith(lower) && seen.add(name)) {
            out.add(value(name, "attr", quoted, typed.length()));
          }
        }
      }
    }
    return out;
  }

  /** The value of a theme item: the text between {@code <item name="...">} and the caret. */
  private List<Proposal> itemText(String text, int offset) {
    int lt = offset > 0 ? text.lastIndexOf('<', offset - 1) : -1;
    if (lt < 0 || !text.startsWith("<item", lt)) {
      return Collections.emptyList();
    }
    int gt = text.indexOf('>', lt);
    if (gt < 0 || gt >= offset || text.charAt(gt - 1) == '/') {
      return Collections.emptyList();
    }
    Matcher m = ITEM_NAME.matcher(text.substring(lt, gt));
    if (!m.find()) {
      return Collections.emptyList();
    }
    String name = m.group(1);
    AttrDef def;
    if (name.startsWith("android:")) {
      name = name.substring("android:".length());
      def = catalog.definition(name);
    } else {
      def = libraries.attributes().definition(name);
      if (def == null && (resources.names("attr").contains(name) || libraries.resources().names("attr").contains(name))) {
        def = new AttrDef(name, Arrays.asList("reference", "color", "string", "dimension"), Collections.<String>emptyList());
      }
    }
    if (def == null) {
      return Collections.emptyList();
    }
    String typed = text.substring(gt + 1, offset);
    int start = 0;
    while (start < typed.length() && Character.isWhitespace(typed.charAt(start))) {
      start++;
    }
    return valuesOf(def, name, typed.substring(start), true);
  }

  private static String join(List<String> parts) {
    StringBuilder sb = new StringBuilder();
    for (String part : parts) {
      if (sb.length() > 0) {
        sb.append('|');
      }
      sb.append(part);
    }
    return sb.toString();
  }
}
