package org.codirex.asm.domain.plugin;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;

/**
 * One line of a plugin's settings page, declared in {@code plugin.json} (ADR-0049). The IDE draws
 * the page and keeps the values in the plugin's own preferences under {@link #key()}, so the
 * plugin reads them with {@code PluginContext.preferences()}.
 */
public final class PluginSetting {

  /** What the line asks for. */
  public enum Type {
    /** An on/off switch; the value is a boolean. */
    BOOLEAN,
    /** A line of text; the value is a string. */
    STRING,
    /** One of a few fixed texts; the value is a string. */
    CHOICE
  }

  /** A plugin declares no more settings than this. */
  public static final int MAX_COUNT = 40;

  private static final Pattern KEY = Pattern.compile("[A-Za-z][A-Za-z0-9_.]{0,39}");

  private final String key;
  private final Type type;
  private final String title;
  private final String summary;
  private final String defaultValue;
  private final List<String> choices;

  private PluginSetting(
      String key, Type type, String title, String summary, String defaultValue, List<String> choices) {
    this.key = key;
    this.type = type;
    this.title = title;
    this.summary = summary;
    this.defaultValue = defaultValue;
    this.choices = Collections.unmodifiableList(choices);
  }

  static PluginSetting parse(Map<?, ?> map) throws PluginException {
    String key = text(map, "key", true, 40);
    if (!KEY.matcher(key).matches()) {
      throw new PluginException("a setting key is letters, digits, '_' and '.': " + key);
    }
    String typeName = text(map, "type", true, 20);
    Type type;
    switch (typeName) {
      case "boolean":
        type = Type.BOOLEAN;
        break;
      case "string":
        type = Type.STRING;
        break;
      case "choice":
        type = Type.CHOICE;
        break;
      default:
        throw new PluginException("setting " + key + " has an unknown type: " + typeName);
    }
    String title = text(map, "title", true, 80);
    String summary = text(map, "summary", false, 200);

    List<String> choices = new ArrayList<>();
    Object rawChoices = map.get("choices");
    if (type == Type.CHOICE) {
      if (!(rawChoices instanceof List) || ((List<?>) rawChoices).isEmpty()) {
        throw new PluginException("setting " + key + " needs a list of choices");
      }
      List<?> list = (List<?>) rawChoices;
      if (list.size() > 20) {
        throw new PluginException("setting " + key + " has more than 20 choices");
      }
      for (Object item : list) {
        if (!(item instanceof String) || ((String) item).isEmpty() || ((String) item).length() > 60) {
          throw new PluginException("the choices of " + key + " must be short, non-empty text");
        }
        if (choices.contains(item)) {
          throw new PluginException("setting " + key + " lists a choice twice: " + item);
        }
        choices.add((String) item);
      }
    } else if (rawChoices != null) {
      throw new PluginException("setting " + key + " has choices but is not a choice");
    }

    Object raw = map.get("default");
    String defaultValue;
    if (type == Type.BOOLEAN) {
      if (raw != null && !(raw instanceof Boolean)) {
        throw new PluginException("the default of " + key + " must be true or false");
      }
      defaultValue = raw == null ? "false" : raw.toString();
    } else {
      if (raw != null && !(raw instanceof String)) {
        throw new PluginException("the default of " + key + " must be text");
      }
      defaultValue = raw == null ? (type == Type.CHOICE ? choices.get(0) : "") : (String) raw;
      if (defaultValue.length() > 200) {
        throw new PluginException("the default of " + key + " is longer than 200 characters");
      }
      if (type == Type.CHOICE && !choices.contains(defaultValue)) {
        throw new PluginException("the default of " + key + " is not one of its choices");
      }
    }
    return new PluginSetting(key, type, title, summary, defaultValue, choices);
  }

  private static String text(Map<?, ?> map, String key, boolean required, int max)
      throws PluginException {
    Object value = map.get(key);
    if (value == null) {
      if (required) {
        throw new PluginException("a setting has no '" + key + "'");
      }
      return "";
    }
    if (!(value instanceof String)) {
      throw new PluginException("'" + key + "' of a setting must be text");
    }
    String text = ((String) value).trim();
    if (required && text.isEmpty()) {
      throw new PluginException("'" + key + "' of a setting is empty");
    }
    if (text.length() > max) {
      throw new PluginException("'" + key + "' of a setting is longer than " + max + " characters");
    }
    return text;
  }

  /** The name the value is stored under, in the plugin's preferences. */
  public String key() {
    return key;
  }

  public Type type() {
    return type;
  }

  public String title() {
    return title;
  }

  /** A line under the title, or empty. */
  public String summary() {
    return summary;
  }

  /** {@code "true"} or {@code "false"} for a switch, else text. What the page shows until changed. */
  public String defaultValue() {
    return defaultValue;
  }

  public boolean defaultBoolean() {
    return Boolean.parseBoolean(defaultValue);
  }

  /** The texts to choose from; empty unless the type is {@link Type#CHOICE}. */
  public List<String> choices() {
    return choices;
  }
}
