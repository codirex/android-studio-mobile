package org.codirex.asm.domain.layoutdesigner;

import java.util.HashSet;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Prepares a layout for the preview overlay (ADR-0040). The overlay is linked as a package of its
 * own on top of the built app, so a reference such as {@code @string/title} would be looked up in
 * the overlay and not found. Every reference to a resource of the app is therefore written with the
 * package of the app ({@code @com.example:string/title}); the ids a layout declares itself
 * ({@code @+id/name}) and the references to the framework stay as they are. The star ({@code @*pkg:})
 * lets the link use resources the built app does not publish, such as the attributes of a library.
 */
public final class OverlayReferences {

  private static final Pattern DECLARED = Pattern.compile("@\\+id/([A-Za-z0-9_.]+)");
  private static final Pattern REFERENCE =
      Pattern.compile(
          "@(\\+?)(anim|animator|array|attr|bool|color|dimen|drawable|font|fraction|id|integer|interpolator|layout|menu|mipmap|navigation|plurals|raw|string|style|transition|xml)/([A-Za-z0-9_.]+)");
  private static final Pattern THEME_ATTR = Pattern.compile("(?<=[\"'])\\?(?:attr/)?([A-Za-z][A-Za-z0-9_.]*)(?=[\"'])");

  private OverlayReferences() {}

  /** The layout text with the references of the app qualified by {@code appPackage}. */
  public static String qualify(String xml, String appPackage) {
    Set<String> declared = new HashSet<>();
    Matcher d = DECLARED.matcher(xml);
    while (d.find()) {
      declared.add(d.group(1));
    }
    StringBuilder out = new StringBuilder(xml.length() + 64);
    Matcher m = REFERENCE.matcher(xml);
    int last = 0;
    while (m.find()) {
      out.append(xml, last, m.start());
      String plus = m.group(1);
      String type = m.group(2);
      String name = m.group(3);
      boolean own = !plus.isEmpty() || (type.equals("id") && declared.contains(name));
      if (own) {
        out.append(m.group());
      } else {
        out.append("@*").append(appPackage).append(':').append(type).append('/').append(name);
      }
      last = m.end();
    }
    out.append(xml, last, xml.length());
    // The attributes of libraries ({@code app:}) belong to the built app, and are not all public.
    return qualifyThemeAttributes(out.toString(), appPackage)
        .replace("http://schemas.android.com/apk/res-auto", "http://schemas.android.com/apk/prv/res/" + appPackage);
  }

  private static String qualifyThemeAttributes(String xml, String appPackage) {
    StringBuilder out = new StringBuilder(xml.length() + 32);
    Matcher m = THEME_ATTR.matcher(xml);
    int last = 0;
    while (m.find()) {
      String name = m.group(1);
      out.append(xml, last, m.start());
      if (name.indexOf(':') >= 0) {
        out.append(m.group());
      } else {
        out.append("?*").append(appPackage).append(":attr/").append(name);
      }
      last = m.end();
    }
    out.append(xml, last, xml.length());
    return out.toString();
  }
}
