package org.codirex.asm.domain.plugin;

/** A plugin package, manifest or index that cannot be used; the message says why. */
public final class PluginException extends Exception {

  public PluginException(String message) {
    super(message);
  }

  public PluginException(String message, Throwable cause) {
    super(message, cause);
  }
}
