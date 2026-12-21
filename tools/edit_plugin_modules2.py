import pathlib

p = pathlib.Path("settings.gradle.kts")
s = p.read_text()
anchor = 'include(":core:storage")\n'
assert s.count(anchor) == 1
s = s.replace(anchor, anchor + 'include(":core:plugin-api")\n')
anchor = 'include(":data:sdk")\n'
assert s.count(anchor) == 1
s = s.replace(anchor, anchor + 'include(":data:plugin")\n')
p.write_text(s)
