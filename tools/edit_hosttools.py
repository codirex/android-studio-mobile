import pathlib


def edit(path, pairs):
    p = pathlib.Path(path)
    s = p.read_text()
    for old, new in pairs:
        assert s.count(old) == 1, (path, old[:60], s.count(old))
        s = s.replace(old, new)
    p.write_text(s)


edit(
    "terminal/service/src/main/java/org/codirex/asm/terminal/service/TerminalEnvironment.java",
    [
        (
            "    syncGradleProperties();\n    // The person's own variables come last",
            "    syncGradleProperties();\n"
            "    // The other programs of the SDK that Google ships for x86-64 (aidl, CMake, Ninja, the\n"
            "    // NDK's tools) are replaced by the userland's, before a build can try to run them.\n"
            "    linkHostTools();\n"
            "    // The person's own variables come last",
        ),
        (
            "  /** The text without the lines from the begin marker to the end marker, both included. */",
            "  /**\n"
            "   * Replaces the x86-64 programs of the SDK with links to the userland's programs of the same\n"
            "   * names (see {@link HostToolLinker}). Tools that Gradle downloads during a build (CMake, the\n"
            "   * NDK) are fixed from the next build on. Best effort: a failure is ignored.\n"
            "   */\n"
            "  void linkHostTools() {\n"
            "    try {\n"
            "      new HostToolLinker(new File(prefix, \"bin\")).linkSdk(sdkRoot);\n"
            "    } catch (RuntimeException e) {\n"
            "      // The build then fails with the program's own message; the terminal still starts.\n"
            "    }\n"
            "  }\n"
            "\n"
            "  /** The text without the lines from the begin marker to the end marker, both included. */",
        ),
    ],
)

edit(
    "docs/adr/0030-android-sdk-manager.md",
    [
        (
            "the programs are replaced by the userland's.",
            "the programs are replaced by the userland's: every time the terminal builds an environment,\n"
            "  each x86-64 program in the folders of build-tools, CMake, platform-tools and the NDK that the\n"
            "  userland also has (`aidl`, `aapt`, `cmake`, `ninja`, `clang`, `llvm-ar`, `make`, ...) becomes a link\n"
            "  to the userland's one (`HostToolLinker`). Tools that Gradle downloads in the middle of a build are\n"
            "  fixed from the next build on. The NDK's `clang` then runs as the userland's `clang` with the NDK's\n"
            "  sysroot; this has not been tried on a device.",
        ),
    ],
)
