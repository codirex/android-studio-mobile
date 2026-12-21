import pathlib

p = pathlib.Path("settings.gradle.kts")
s = p.read_text()
anchor = 'include(":domain:git")\n'
assert s.count(anchor) == 1
p.write_text(s.replace(anchor, anchor + 'include(":domain:plugin")\n'))
