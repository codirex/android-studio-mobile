"""One-off: T-007, refresh stale documents."""
import re
from pathlib import Path


def sub(path, old, new):
    text = Path(path).read_text()
    assert text.count(old) == 1, (path, old, text.count(old))
    Path(path).write_text(text.replace(old, new))


ADR = Path('docs/adr')

# Statuses that lag behind the code.
for f in sorted(ADR.glob('0*.md')):
    n = int(f.name[:4])
    t = f.read_text()
    if f.name == '0026-lexer-highlighting.md':
        t = t.replace('Status: Proposed', 'Status: Superseded by ADR-0026 (TextMate grammars; both records took the number 0026)', 1)
    elif 9 <= n <= 30:
        t = re.sub(r'^Status: Proposed$', 'Status: Accepted', t, count=1, flags=re.M)
    elif n in (44, 45):
        t = t.replace('Status: accepted (in progress)', 'Status: Accepted', 1)
    elif n == 49:
        t = re.sub(r'^Status: proposed.*$', 'Status: Accepted', t, count=1, flags=re.M)
    elif n == 46 and not re.search(r'^(Status:|## Status)', t, flags=re.M):
        title, rest = t.split('\n', 1)
        t = title + '\n\nStatus: Accepted\n' + rest
    f.write_text(t)


def row(f, prefix):
    t = f.read_text()
    title = re.sub(r'^#\s*(ADR[- ]?\d+\s*[:.]?\s*)?', '', t.split('\n', 1)[0]).strip()
    m = re.search(r'^Status:\s*(.+)$', t, flags=re.M) or re.search(r'^## Status\s*\n+(.+)$', t, flags=re.M)
    status = m.group(1).split('(')[0].split('. ')[0].strip().rstrip('.')
    status = status[0].upper() + status[1:]
    if f.name == '0026-lexer-highlighting.md':
        status = 'Superseded by ADR-0026 (TextMate)'
    return '| [%s](%s%s) | %s | %s |' % (f.name[:4], prefix, f.name, title, status)


def index(path, prefix, end):
    t = Path(path).read_text()
    head = t[:t.index('|---|---|---|\n') + len('|---|---|---|\n')]
    rows = '\n'.join(row(f, prefix) for f in sorted(ADR.glob('0*.md')))
    tail = t[t.index(end):] if end else ''
    Path(path).write_text(head + rows + '\n' + ('\n' + tail if tail else ''))


index('docs/adr/README.md', '', '## Template')

D = '.ai/decisions/README.md'
t = Path(D).read_text()
a, b = t.index('**Next free number'), t.index('Do not edit an accepted ADR')
t = t[:a] + '**Next free number: 0051.** ' + t[b:]
a, b = t.index('Notes (verified 2026-12-26):'), t.index('## Index')
t = t[:a] + ('Note: the number 0026 was used twice; the TextMate record is the one in force.\n\n') + t[b:]
t = t.replace('## Index (generated from the ADR files, 2026-12-26)', '## Index (generated from the ADR files, 2026-12-30)')
Path(D).write_text(t)
index(D, '../../docs/adr/', None)

sub('docs/plugin-language-servers-testing.md', ' (ADR-0051)', '')
sub('.ai/coordination/STATUS.md', 'ADR-0050, ADR-0051, ', 'ADR-0050, ')

t = Path('README.md').read_text()
a, b = t.index('> **Status: pre-alpha.**'), t.index('## Goals')
t = t[:a] + '''> **Status: pre-alpha, no release yet.** Built by CI and tried by the owner on a device: projects and
> templates, the editor, the terminal and its userland, Gradle builds, the JDK and SDK managers,
> language servers (Java, XML, Kotlin, C/C++), a layout preview and drawable editor, Git, and
> plugins. The XML and Kotlin servers on JDK 21 are still to be published. Current state:
> [STATUS](.ai/coordination/STATUS.md).

''' + t[b:]
t = t.replace('project creation, a code editor, a real terminal, builds and, later, language servers and a visual UI designer.',
              'project creation, a code editor, a real terminal, builds, language servers, layout tools, Git and plugins.')
Path('README.md').write_text(t)

sub('docs/ROADMAP.md', '## v1.0.0\n', '''> This is the original plan, kept for its order and reasons. Much of it is already built without
> separate releases; what exists is listed in [STATUS](../.ai/coordination/STATUS.md).

## v1.0.0
''')

K = '.ai/knowledge/known-issues.md'
t = Path(K).read_text()
a, b = t.index('## Stale documents'), t.index('## Product decisions')
t = t[:a] + '''## Device testing

The owner stated on 2026-12-30 that he tried and tested everything. Per-feature results were not
recorded, and agents cannot run Android code, so later changes need CI and his testing again.

''' + t[b:]
Path(K).write_text(t)

T = Path('.ai/coordination/TASKS.md')
lines = T.read_text().split('\n')
for i, line in enumerate(lines):
    if line.startswith('| T-007 |'):
        cells = line.split('|')
        cells[3] = ' Completed '
        cells[-2] = ' Done 2026-12-30 by Claude Sonnet 5.6: README, ROADMAP note, ADR indexes and statuses, known issues '
        lines[i] = '|'.join(cells)
T.write_text('\n'.join(lines))

sub('.ai/history/CHANGELOG.md', '# ', '# ') if False else None
C = Path('.ai/history/CHANGELOG.md')
t = C.read_text()
entry = '- Refreshed README, ROADMAP, ADR indexes and statuses, and known issues (T-007).\n'
if '## 2026-12-30\n' in t:
    t = t.replace('## 2026-12-30\n', '## 2026-12-30\n' + entry, 1)
else:
    a = t.index('## 2026-')
    t = t[:a] + '## 2026-12-30\n' + entry + '\n' + t[a:]
C.write_text(t)

sub('HANDOFF.md', 'Suggested: T-007 (stale documents), then decide on a first release.',
    'T-007 (stale documents) is done. Suggested next: publish the newer sample to the catalog, then\n   a first release.')
