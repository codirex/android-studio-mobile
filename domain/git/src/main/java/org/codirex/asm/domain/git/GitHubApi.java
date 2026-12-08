package org.codirex.asm.domain.git;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** The pure part of creating a repository on GitHub: the request body and the reading of the answer. */
public final class GitHubApi {

  private static final Pattern NAME = Pattern.compile("[A-Za-z0-9._-]{1,100}");
  private static final Pattern CLONE_URL = Pattern.compile("\"clone_url\"\\s*:\\s*\"([^\"]+)\"");
  private static final Pattern MESSAGE = Pattern.compile("\"message\"\\s*:\\s*\"((?:[^\"\\\\]|\\\\.)*)\"");

  private GitHubApi() {}

  /** Whether {@code name} may be the name of a repository. */
  public static boolean isValidRepoName(String name) {
    return name != null && NAME.matcher(name).matches() && !name.equals(".") && !name.equals("..");
  }

  /** The JSON body of {@code POST /user/repos}; the name must be valid. */
  public static String createRepoBody(String name, boolean isPrivate) {
    if (!isValidRepoName(name)) {
      throw new IllegalArgumentException("not a repository name: " + name);
    }
    return "{\"name\":\"" + name + "\",\"private\":" + isPrivate + ",\"auto_init\":false}";
  }

  /** The HTTPS address to clone from, or null if the answer has none. */
  public static String parseCloneUrl(String json) {
    if (json == null) {
      return null;
    }
    Matcher m = CLONE_URL.matcher(json);
    return m.find() ? m.group(1).replace("\\/", "/") : null;
  }

  /** The message of an error answer, or null. */
  public static String parseMessage(String json) {
    if (json == null) {
      return null;
    }
    Matcher m = MESSAGE.matcher(json);
    return m.find() ? m.group(1).replace("\\\"", "\"").replace("\\/", "/") : null;
  }
}
