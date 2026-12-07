package org.codirex.asm.domain.git;

import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Where a repository lives, read from the address a person pastes (https, ssh or {@code owner/repo}). */
public final class GitRemote {

  private static final Pattern HTTPS =
      Pattern.compile("^https?://(?:[^/@\\s]+@)?([A-Za-z0-9.-]+)(?::\\d+)?/(.+?)/([^/\\s]+?)(?:\\.git)?/?$");
  private static final Pattern SCP =
      Pattern.compile("^(?:[A-Za-z0-9._-]+@)?([A-Za-z0-9.-]+):(?!//)(.+?)/([^/\\s]+?)(?:\\.git)?/?$");
  private static final Pattern SSH_URL =
      Pattern.compile("^ssh://(?:[^/@\\s]+@)?([A-Za-z0-9.-]+)(?::\\d+)?/(.+?)/([^/\\s]+?)(?:\\.git)?/?$");
  private static final Pattern SHORT = Pattern.compile("^([A-Za-z0-9_.-]+)/([A-Za-z0-9_.-]+)$");

  private final String url;
  private final String host;
  private final String owner;
  private final String repo;
  private final boolean ssh;

  private GitRemote(String url, String host, String owner, String repo, boolean ssh) {
    this.url = url;
    this.host = host.toLowerCase(Locale.ROOT);
    this.owner = owner;
    this.repo = repo;
    this.ssh = ssh;
  }

  /** The remote an address names, or null if it is not one. {@code owner/repo} means GitHub. */
  public static GitRemote parse(String text) {
    if (text == null) {
      return null;
    }
    String s = text.trim();
    if (s.isEmpty() || s.startsWith("-") || s.indexOf(' ') >= 0 || s.length() > 500) {
      return null;
    }
    Matcher m = HTTPS.matcher(s);
    if (m.matches()) {
      return new GitRemote(s, m.group(1), m.group(2), m.group(3), false);
    }
    m = SSH_URL.matcher(s);
    if (m.matches()) {
      return new GitRemote(s, m.group(1), m.group(2), m.group(3), true);
    }
    m = SCP.matcher(s);
    if (m.matches()) {
      return new GitRemote(s, m.group(1), m.group(2), m.group(3), true);
    }
    m = SHORT.matcher(s);
    if (m.matches()) {
      return new GitRemote(
          "https://github.com/" + m.group(1) + "/" + m.group(2) + ".git",
          "github.com",
          m.group(1),
          m.group(2).replaceAll("\\.git$", ""),
          false);
    }
    return null;
  }

  /** The address to hand to {@code git clone}. */
  public String url() {
    return url;
  }

  public String host() {
    return host;
  }

  public String owner() {
    return owner;
  }

  public String repo() {
    return repo;
  }

  public boolean isSsh() {
    return ssh;
  }

  public boolean isGitHub() {
    return "github.com".equals(host);
  }

  /** The folder name a clone gets by default. */
  public String folderName() {
    return repo;
  }
}
