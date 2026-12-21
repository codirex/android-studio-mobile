# ADR-0048: Background work and atomic writes

Status: accepted

## Context

A review of the code (the audit of December 2026) found two kinds of defect that repeat:

- **Background work nobody owns.** The code starts about forty threads and executors by hand
  (`new Thread`, `Executors.new...`). Most are fine, but each one decides alone when it ends, what
  it touches after its screen is gone, and whether anything waits for it. Two real bugs came from
  this: a save that ran after its file was renamed, and a terminal that was killed without a
  chance to close.
- **Files written in place.** `Files.write` truncates the target first. A crash, a full disk or a
  second writer in the middle leaves half a file. For a layout, a resource file or a source file
  that is the user's work.

## Decision

- **Background work.** Work that belongs to the app (builds, indexing, installs, language
  servers) runs on a Realm from `core:concurrency` (ADR-0004). A screen that needs one worker owns
  an executor with a name and shuts it down when the screen ends. A raw thread is for the pump of
  one process or stream (terminal readers, stdio bridges) and ends with it.
- **Writes.** Content the user would miss is written with `AtomicFiles.write` (`domain:common`):
  temporary file in the same folder, `fsync`, then one atomic move. Domain code and everything
  above it use that class. `core:fs` (`FileOperations.writeText`) and the terminal modules cannot
  see `domain:common` (ADR-0003) and keep their own atomic write.
- **Rules that guard this** live in `tools/check_policies.py`, run by CI next to the layering
  check. It counts `new Thread`/`Executors.new...`, `File.renameTo` and `Files.write` per file and
  compares them with `tools/policy-baseline.json`. A file may use fewer than its baseline, never
  more, and a file not in the baseline may use none. A deliberate new use is added with
  `python3 tools/check_policies.py --update` and is visible in the review of that file.

## Consequences

- Existing uses are frozen, not migrated: the baseline lists them, and each one that is removed
  can be locked in with `--update`. The raw threads in `EditorFragment` and the writes to
  generated files (formatter profile, launcher scripts, SDK lists) are the next candidates.
- Moving a write to `AtomicFiles` changes the inode of the file, so a program that holds the old
  file open (a tail, a watcher on the path) sees the old content. The editor already reloads on
  external change; nothing else watches these files.
- The check is textual. It finds the calls above, not every way of starting a thread; reviews
  still matter.
