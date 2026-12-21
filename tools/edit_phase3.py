import pathlib


def edit(path, pairs):
    p = pathlib.Path(path)
    s = p.read_text()
    for old, new in pairs:
        assert s.count(old) == 1, (path, old[:60], s.count(old))
        s = s.replace(old, new)
    p.write_text(s)


IMPORT = "import org.codirex.asm.domain.common.AtomicFiles;\n"


def with_import(path, pairs):
    s = pathlib.Path(path).read_text()
    first = s.index("\nimport ") + 1
    edit(path, pairs + [(s[first:first + 7] + s[first + 7:s.index("\n", first) + 1],
                         IMPORT + s[first:s.index("\n", first) + 1])])


DEP = '    implementation(project(":domain:common"))\n'

edit("domain/resmanager/build.gradle.kts",
     [("dependencies {\n", "dependencies {\n" + DEP)])
edit("feature/editor/build.gradle.kts",
     [('    implementation(project(":domain:lsp"))\n', DEP + '    implementation(project(":domain:lsp"))\n')])
edit("app/build.gradle.kts",
     [('    implementation(project(":domain:editor"))\n', DEP + '    implementation(project(":domain:editor"))\n')])

with_import(
    "domain/resmanager/src/main/java/org/codirex/asm/domain/resmanager/ResourceEditor.java",
    [("    Files.write(file.toPath(), text.getBytes(StandardCharsets.UTF_8));\n",
      "    AtomicFiles.write(file, text);\n")])
edit("feature/editor/src/main/java/org/codirex/asm/feature/editor/EditorFragment.java",
     [("        java.nio.file.Files.write(file.toPath(), changed.getBytes(java.nio.charset.StandardCharsets.UTF_8));\n",
       "        org.codirex.asm.domain.common.AtomicFiles.write(file, changed);\n")])
for name in ("DesignerFragment", "DrawableEditorFragment"):
    with_import(f"app/src/main/java/org/codirex/asm/{name}.java",
                [("            Files.write(file.toPath(), snapshot.getBytes(StandardCharsets.UTF_8));\n",
                  "            AtomicFiles.write(file, snapshot);\n")])
