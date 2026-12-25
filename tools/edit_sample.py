import pathlib


def edit(path, pairs):
    p = pathlib.Path(path)
    s = p.read_text()
    for old, new in pairs:
        n = s.count(old)
        assert n == 1, (path, n, old[:70])
        s = s.replace(old, new)
    p.write_text(s)


# The sample is a build of its own, not a module of the IDE.
edit("tools/check_layering.py", [
    ('SKIPPED_DIRS = {"build-logic", "build", ".git", ".gradle", "tools", "docs"}',
     'SKIPPED_DIRS = {"build-logic", "build", ".git", ".gradle", "tools", "docs", "samples"}'),
])
edit(".github/workflows/ci.yml", [
    ("          if-no-files-found: error\n", """          if-no-files-found: error

  # The sample plugin (samples/hello-plugin) is built on its own, against the plugin API. It proves
  # a plugin can be built from the API and the resources, and gives a package to try on a device.
  sample-plugin:
    name: Sample plugin (.asmext)
    runs-on: ubuntu-latest
    timeout-minutes: 20
    needs: layering
    steps:
      - uses: actions/checkout@v4

      - uses: actions/setup-java@v4
        with:
          distribution: temurin
          java-version: 17

      - name: Accept Android SDK licenses
        run: yes | "$ANDROID_HOME/cmdline-tools/latest/bin/sdkmanager" --licenses > /dev/null || true

      - uses: gradle/actions/setup-gradle@v4
        with:
          gradle-version: "9.5.0"

      - name: Build the sample plugin
        run: gradle -p samples/hello-plugin :plugin:asmext --stacktrace

      - name: The package holds what the IDE needs
        run: |
          package=samples/hello-plugin/plugin/build/asmext/hello.asmext
          unzip -l "$package"
          unzip -l "$package" | grep -q ' plugin.json$'
          unzip -l "$package" | grep -q ' classes.dex$'
          unzip -l "$package" | grep -q ' res/plugin.apk$'

      - uses: actions/upload-artifact@v4
        with:
          name: hello-plugin-asmext
          path: samples/hello-plugin/plugin/build/asmext/hello.asmext
          if-no-files-found: error
"""),
])
