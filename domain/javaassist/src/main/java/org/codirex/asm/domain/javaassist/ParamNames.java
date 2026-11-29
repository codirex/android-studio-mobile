package org.codirex.asm.domain.javaassist;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Names for the parameters of a generated method: the usual Android ones, else from the types. */
final class ParamNames {

  private static final Map<String, String[]> KNOWN = new HashMap<>();

  private static void k(String name, int count, String... names) {
    KNOWN.put(name + "/" + count, names);
  }

  static {
    k("onCreate", 1, "savedInstanceState");
    k("onPostCreate", 1, "savedInstanceState");
    k("onSaveInstanceState", 1, "outState");
    k("onSaveInstanceState", 2, "outState", "outPersistentState");
    k("onRestoreInstanceState", 1, "savedInstanceState");
    k("onCreateOptionsMenu", 1, "menu");
    k("onPrepareOptionsMenu", 1, "menu");
    k("onOptionsItemSelected", 1, "item");
    k("onContextItemSelected", 1, "item");
    k("onMenuItemClick", 1, "item");
    k("onNavigationItemSelected", 1, "item");
    k("onActivityResult", 3, "requestCode", "resultCode", "data");
    k("onRequestPermissionsResult", 3, "requestCode", "permissions", "grantResults");
    k("onRequestPermissionsResult", 4, "requestCode", "permissions", "grantResults", "deviceId");
    k("onCreateView", 3, "inflater", "container", "savedInstanceState");
    k("onViewCreated", 2, "view", "savedInstanceState");
    k("onCreateViewHolder", 2, "parent", "viewType");
    k("onBindViewHolder", 2, "holder", "position");
    k("onBindViewHolder", 3, "holder", "position", "payloads");
    k("onClick", 1, "v");
    k("onLongClick", 1, "v");
    k("onTouch", 2, "v", "event");
    k("onFocusChange", 2, "v", "hasFocus");
    k("onKeyDown", 2, "keyCode", "event");
    k("onKeyUp", 2, "keyCode", "event");
    k("onNewIntent", 1, "intent");
    k("onConfigurationChanged", 1, "newConfig");
    k("onWindowFocusChanged", 1, "hasFocus");
    k("onTrimMemory", 1, "level");
    k("onStartCommand", 3, "intent", "flags", "startId");
    k("onBind", 1, "intent");
    k("onUnbind", 1, "intent");
    k("onReceive", 2, "context", "intent");
    k("onAttach", 1, "context");
    k("onTextChanged", 4, "s", "start", "before", "count");
    k("beforeTextChanged", 4, "s", "start", "count", "after");
    k("afterTextChanged", 1, "s");
    k("onItemSelected", 4, "parent", "view", "position", "id");
    k("onItemClick", 4, "parent", "view", "position", "id");
    k("onCheckedChanged", 2, "buttonView", "isChecked");
    k("onEditorAction", 3, "v", "actionId", "event");
    k("onSharedPreferenceChanged", 2, "sharedPreferences", "key");
    k("onMeasure", 2, "widthMeasureSpec", "heightMeasureSpec");
    k("onLayout", 5, "changed", "left", "top", "right", "bottom");
    k("onSizeChanged", 4, "w", "h", "oldw", "oldh");
    k("onDraw", 1, "canvas");
    k("onTouchEvent", 1, "event");
    k("onInterceptTouchEvent", 1, "ev");
    k("dispatchTouchEvent", 1, "ev");
    k("handleMessage", 1, "msg");
    k("equals", 1, "obj");
  }

  private static final Set<String> KEYWORDS = new HashSet<>(java.util.Arrays.asList(
      "abstract", "assert", "boolean", "break", "byte", "case", "catch", "char", "class", "const",
      "continue", "default", "do", "double", "else", "enum", "extends", "final", "finally", "float",
      "for", "goto", "if", "implements", "import", "instanceof", "int", "interface", "long", "native",
      "new", "package", "private", "protected", "public", "return", "short", "static", "strictfp",
      "super", "switch", "synchronized", "this", "throw", "throws", "transient", "try", "void",
      "volatile", "while"));

  private ParamNames() {}

  /** One name per parameter type (as written in source), all different and none a keyword. */
  static List<String> of(String method, List<String> types) {
    String[] known = KNOWN.get(method + "/" + types.size());
    List<String> names = new ArrayList<>();
    for (int i = 0; i < types.size(); i++) {
      String name = known != null ? known[i] : fromType(types.get(i));
      names.add(unique(name, names));
    }
    return names;
  }

  private static String unique(String name, List<String> taken) {
    String candidate = name;
    for (int n = 2; taken.contains(candidate); n++) {
      candidate = name + n;
    }
    return candidate;
  }

  private static String fromType(String type) {
    String t = type;
    boolean array = false;
    while (t.endsWith("[]")) {
      t = t.substring(0, t.length() - 2);
      array = true;
    }
    int lt = t.indexOf('<');
    if (lt >= 0) {
      t = t.substring(0, lt);
    }
    t = t.substring(t.lastIndexOf('.') + 1);
    String base;
    switch (t) {
      case "boolean":
        base = "flag";
        break;
      case "int":
        base = "i";
        break;
      case "long":
        base = "l";
        break;
      case "float":
        base = "f";
        break;
      case "double":
        base = "d";
        break;
      case "char":
        base = "c";
        break;
      case "byte":
        base = "b";
        break;
      case "short":
        base = "s";
        break;
      default:
        base = t.isEmpty() ? "arg" : Character.toLowerCase(t.charAt(0)) + t.substring(1);
    }
    if (array) {
      base = base + "s";
    }
    return KEYWORDS.contains(base) ? base + "Value" : base;
  }
}
