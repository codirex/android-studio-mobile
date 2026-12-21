package org.codirex.asm.domain.plugin;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** A version such as {@code 1.4.2} or {@code 2.0.0-beta1}, ordered by its numbers. */
public final class PluginVersion implements Comparable<PluginVersion> {

  private static final Pattern FORMAT = Pattern.compile("(\\d{1,6})\\.(\\d{1,6})\\.(\\d{1,6})(?:-([0-9A-Za-z.]{1,32}))?");

  private final int major;
  private final int minor;
  private final int patch;
  private final String suffix;

  private PluginVersion(int major, int minor, int patch, String suffix) {
    this.major = major;
    this.minor = minor;
    this.patch = patch;
    this.suffix = suffix;
  }

  public static PluginVersion parse(String text) throws PluginException {
    Matcher m = text == null ? null : FORMAT.matcher(text);
    if (m == null || !m.matches()) {
      throw new PluginException("not a version (use 1.2.3): " + text);
    }
    return new PluginVersion(
        Integer.parseInt(m.group(1)),
        Integer.parseInt(m.group(2)),
        Integer.parseInt(m.group(3)),
        m.group(4));
  }

  /** A pre-release ({@code 1.0.0-beta1}) is older than the release it leads to. */
  @Override
  public int compareTo(PluginVersion other) {
    if (major != other.major) {
      return Integer.compare(major, other.major);
    }
    if (minor != other.minor) {
      return Integer.compare(minor, other.minor);
    }
    if (patch != other.patch) {
      return Integer.compare(patch, other.patch);
    }
    if (suffix == null || other.suffix == null) {
      return suffix == null ? (other.suffix == null ? 0 : 1) : -1;
    }
    return suffix.compareTo(other.suffix);
  }

  @Override
  public boolean equals(Object o) {
    return o instanceof PluginVersion && compareTo((PluginVersion) o) == 0;
  }

  @Override
  public int hashCode() {
    return (major * 31 + minor) * 31 + patch + (suffix == null ? 0 : suffix.hashCode());
  }

  @Override
  public String toString() {
    return major + "." + minor + "." + patch + (suffix == null ? "" : "-" + suffix);
  }
}
