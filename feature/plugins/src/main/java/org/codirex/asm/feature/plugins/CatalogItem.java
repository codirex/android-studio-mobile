package org.codirex.asm.feature.plugins;

/** One plugin the catalog offers, with how it relates to what is installed. */
public final class CatalogItem {

  public enum State {
    /** Not installed. */
    NEW,
    /** Installed at this version or a newer one. */
    INSTALLED,
    /** Installed, and the catalog has a newer version. */
    UPDATE,
    /** Needs a newer plugin API than this IDE has. */
    INCOMPATIBLE
  }

  public final String id;
  public final String name;
  public final String version;
  public final String author;
  public final String description;
  public final long size;
  public final State state;

  /** The installed version when there is one, else null. */
  public final String installedVersion;

  public CatalogItem(
      String id,
      String name,
      String version,
      String author,
      String description,
      long size,
      State state,
      String installedVersion) {
    this.id = id;
    this.name = name;
    this.version = version;
    this.author = author;
    this.description = description;
    this.size = size;
    this.state = state;
    this.installedVersion = installedVersion;
  }
}
