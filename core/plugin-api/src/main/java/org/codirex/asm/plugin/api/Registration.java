package org.codirex.asm.plugin.api;

/** Something a plugin registered; {@link #unregister()} takes it back. Safe to call twice. */
public interface Registration {

  void unregister();
}
