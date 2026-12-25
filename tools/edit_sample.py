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
