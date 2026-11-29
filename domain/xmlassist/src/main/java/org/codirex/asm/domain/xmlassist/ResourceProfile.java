package org.codirex.asm.domain.xmlassist;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * The kind of Android XML file other than a layout and a values file that completion knows: the
 * manifest, menus, navigation graphs and drawables. It says which tags may stand where and which
 * styleable of the framework (and of the libraries) describes the attributes of a tag. Detected by
 * the root element, so the file's path does not matter.
 */
enum ResourceProfile {
  LAYOUT,
  MANIFEST,
  MENU,
  NAVIGATION,
  DRAWABLE;

  private static final Pattern ROOT = Pattern.compile("<([A-Za-z][\\w.-]*)");

  private static final List<String> DRAWABLE_ROOTS =
      Arrays.asList(
          "vector", "shape", "selector", "layer-list", "ripple", "inset", "rotate", "clip", "scale",
          "bitmap", "nine-patch", "level-list", "animated-selector", "transition", "animated-vector",
          "adaptive-icon");

  /** The first element of the text, or null. */
  static String rootTag(String text) {
    Matcher m = ROOT.matcher(text);
    while (m.find()) {
      if (text.startsWith("<!", m.start()) || text.startsWith("<?", m.start())) {
        continue;
      }
      return m.group(1);
    }
    return null;
  }

  /** The profile of a text: by its root element; a layout when none else fits. */
  static ResourceProfile of(String text) {
    String root = rootTag(text);
    if ("manifest".equals(root)) {
      return MANIFEST;
    }
    if ("menu".equals(root)) {
      return MENU;
    }
    if ("navigation".equals(root)) {
      return NAVIGATION;
    }
    if (root != null && DRAWABLE_ROOTS.contains(root)) {
      return DRAWABLE;
    }
    return LAYOUT;
  }

  /** The tags that may stand inside {@code parent} (null: at the root). */
  List<String> tags(String parent) {
    switch (this) {
      case MANIFEST:
        if (parent == null) {
          return Arrays.asList("manifest");
        }
        switch (parent) {
          case "manifest":
            return Arrays.asList(
                "application", "uses-permission", "uses-permission-sdk-23", "uses-feature",
                "uses-sdk", "permission", "queries", "supports-screens");
          case "application":
            return Arrays.asList(
                "activity", "activity-alias", "service", "receiver", "provider", "meta-data",
                "uses-library", "profileable");
          case "activity":
          case "activity-alias":
          case "service":
          case "receiver":
            return Arrays.asList("intent-filter", "meta-data");
          case "intent-filter":
            return Arrays.asList("action", "category", "data");
          case "provider":
            return Arrays.asList("meta-data", "grant-uri-permission", "path-permission");
          default:
            return Collections.emptyList();
        }
      case MENU:
        if (parent == null) {
          return Arrays.asList("menu");
        }
        return parent.equals("menu") || parent.equals("group")
            ? Arrays.asList("item", "group")
            : parent.equals("item") ? Arrays.asList("menu") : Collections.<String>emptyList();
      case NAVIGATION:
        if (parent == null) {
          return Arrays.asList("navigation");
        }
        if (parent.equals("navigation")) {
          return Arrays.asList(
              "fragment", "activity", "dialog", "action", "argument", "deepLink", "include",
              "navigation");
        }
        return parent.equals("fragment") || parent.equals("activity") || parent.equals("dialog")
            ? Arrays.asList("action", "argument", "deepLink")
            : Collections.<String>emptyList();
      case DRAWABLE:
        if (parent == null) {
          return DRAWABLE_ROOTS;
        }
        switch (parent) {
          case "vector":
          case "group":
            return Arrays.asList("path", "group", "clip-path");
          case "shape":
            return Arrays.asList("solid", "stroke", "corners", "gradient", "padding", "size");
          case "selector":
          case "layer-list":
          case "ripple":
          case "level-list":
          case "transition":
          case "animated-selector":
            return Arrays.asList("item");
          case "item":
            return DRAWABLE_ROOTS;
          default:
            return Collections.emptyList();
        }
      default:
        return Collections.emptyList();
    }
  }

  /** The framework styleables that describe the attributes of a tag. */
  List<String> frameworkStyleables(String tag, String parent) {
    List<String> out = new ArrayList<>();
    if (tag == null) {
      return out;
    }
    switch (this) {
      case MANIFEST:
        out.add("AndroidManifest" + camel(tag));
        if (tag.equals("uses-permission-sdk-23")) {
          out.add("AndroidManifestUsesPermission");
        }
        if (tag.equals("manifest")) {
          out.clear();
          out.add("AndroidManifest");
        }
        return out;
      case MENU:
        out.add(tag.equals("menu") ? "Menu" : tag.equals("group") ? "MenuGroup" : "MenuItem");
        return out;
      case DRAWABLE:
        switch (tag) {
          case "vector":
            out.add("VectorDrawable");
            break;
          case "path":
            out.add("VectorDrawablePath");
            break;
          case "group":
            out.add("VectorDrawableGroup");
            break;
          case "clip-path":
            out.add("VectorDrawableClipPath");
            break;
          case "shape":
            out.add("GradientDrawable");
            break;
          case "solid":
          case "stroke":
          case "corners":
          case "gradient":
          case "padding":
          case "size":
            out.add("GradientDrawable" + camel(tag));
            break;
          case "item":
            if ("selector".equals(parent) || "animated-selector".equals(parent)) {
              out.add("StateListDrawableItem");
              out.add("DrawableStates");
            } else if ("level-list".equals(parent)) {
              out.add("LevelListDrawableItem");
            } else {
              out.add("LayerDrawableItem");
            }
            break;
          case "selector":
            out.add("StateListDrawable");
            break;
          case "layer-list":
          case "transition":
            out.add("LayerDrawable");
            break;
          case "level-list":
            out.add("LevelListDrawable");
            break;
          case "animated-selector":
            out.add("AnimatedStateListDrawable");
            break;
          default:
            out.add(camel(tag) + "Drawable");
            break;
        }
        return out;
      default:
        return out;
    }
  }

  /** The styleables of the libraries that describe the attributes of a tag (app: namespace). */
  List<String> libraryStyleables(String tag, String parent) {
    List<String> out = new ArrayList<>(frameworkStyleables(tag, parent));
    if (this == NAVIGATION && tag != null) {
      switch (tag) {
        case "navigation":
          out.addAll(Arrays.asList("NavGraphNavigator", "Navigator"));
          break;
        case "fragment":
          out.addAll(Arrays.asList("FragmentNavigator", "Navigator"));
          break;
        case "activity":
          out.addAll(Arrays.asList("ActivityNavigator", "Navigator"));
          break;
        case "dialog":
          out.addAll(Arrays.asList("DialogFragmentNavigator", "Navigator"));
          break;
        case "action":
          out.add("NavAction");
          break;
        case "argument":
          out.add("NavArgument");
          break;
        case "deepLink":
          out.add("NavDeepLink");
          break;
        case "include":
          out.add("NavInclude");
          break;
        default:
          break;
      }
    }
    return out;
  }

  /** {@code uses-permission} to {@code UsesPermission}. */
  private static String camel(String tag) {
    StringBuilder sb = new StringBuilder();
    boolean up = true;
    for (char c : tag.toCharArray()) {
      if (c == '-' || c == '_') {
        up = true;
      } else {
        sb.append(up ? Character.toUpperCase(c) : c);
        up = false;
      }
    }
    return sb.toString();
  }

  /** The values of the {@code android:name} of a manifest tag, where there is a fixed set. */
  static List<String> manifestNames(String tag) {
    if (tag == null) {
      return Collections.emptyList();
    }
    switch (tag) {
      case "uses-permission":
      case "uses-permission-sdk-23":
      case "permission":
        return PERMISSIONS;
      case "action":
        return ACTIONS;
      case "category":
        return CATEGORIES;
      case "uses-feature":
        return FEATURES;
      default:
        return Collections.emptyList();
    }
  }

  private static final List<String> PERMISSIONS =
      Arrays.asList(
          "android.permission.INTERNET", "android.permission.ACCESS_NETWORK_STATE",
          "android.permission.ACCESS_WIFI_STATE", "android.permission.CAMERA",
          "android.permission.RECORD_AUDIO", "android.permission.READ_CONTACTS",
          "android.permission.WRITE_CONTACTS", "android.permission.READ_CALENDAR",
          "android.permission.WRITE_CALENDAR", "android.permission.ACCESS_FINE_LOCATION",
          "android.permission.ACCESS_COARSE_LOCATION",
          "android.permission.ACCESS_BACKGROUND_LOCATION",
          "android.permission.READ_EXTERNAL_STORAGE", "android.permission.WRITE_EXTERNAL_STORAGE",
          "android.permission.MANAGE_EXTERNAL_STORAGE", "android.permission.READ_MEDIA_IMAGES",
          "android.permission.READ_MEDIA_VIDEO", "android.permission.READ_MEDIA_AUDIO",
          "android.permission.POST_NOTIFICATIONS", "android.permission.VIBRATE",
          "android.permission.WAKE_LOCK", "android.permission.RECEIVE_BOOT_COMPLETED",
          "android.permission.FOREGROUND_SERVICE", "android.permission.SYSTEM_ALERT_WINDOW",
          "android.permission.BLUETOOTH", "android.permission.BLUETOOTH_ADMIN",
          "android.permission.BLUETOOTH_CONNECT", "android.permission.BLUETOOTH_SCAN",
          "android.permission.NFC", "android.permission.READ_PHONE_STATE",
          "android.permission.CALL_PHONE", "android.permission.SEND_SMS",
          "android.permission.READ_SMS", "android.permission.REQUEST_INSTALL_PACKAGES",
          "android.permission.QUERY_ALL_PACKAGES", "android.permission.USE_BIOMETRIC",
          "android.permission.SCHEDULE_EXACT_ALARM", "android.permission.CHANGE_NETWORK_STATE");

  private static final List<String> ACTIONS =
      Arrays.asList(
          "android.intent.action.MAIN", "android.intent.action.VIEW", "android.intent.action.SEND",
          "android.intent.action.SENDTO", "android.intent.action.SEND_MULTIPLE",
          "android.intent.action.EDIT", "android.intent.action.PICK",
          "android.intent.action.DIAL", "android.intent.action.SEARCH",
          "android.intent.action.BOOT_COMPLETED", "android.intent.action.PROCESS_TEXT");

  private static final List<String> CATEGORIES =
      Arrays.asList(
          "android.intent.category.LAUNCHER", "android.intent.category.DEFAULT",
          "android.intent.category.BROWSABLE", "android.intent.category.HOME",
          "android.intent.category.LEANBACK_LAUNCHER", "android.intent.category.APP_BROWSER");

  private static final List<String> FEATURES =
      Arrays.asList(
          "android.hardware.camera", "android.hardware.camera.autofocus",
          "android.hardware.location.gps", "android.hardware.bluetooth",
          "android.hardware.bluetooth_le", "android.hardware.nfc", "android.hardware.telephony",
          "android.hardware.touchscreen", "android.hardware.wifi", "android.hardware.microphone",
          "android.software.leanback", "android.hardware.fingerprint");
}
