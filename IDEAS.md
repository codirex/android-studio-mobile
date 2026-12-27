# Idea bank

Ideas and possible improvements found while working. **Do not implement an idea without a task in
`.ai/coordination/TASKS.md`** (and the owner's wish where it changes the product). Add new ideas at the
end; set the status instead of deleting. Statuses: `Proposed | Accepted (task T-nnn) | Rejected | Done`.

| Id | Idea | Problem it solves | Expected benefit | Technical impact | Priority | Status |
|---|---|---|---|---|---|---|
| I-001 | A GitHub Actions workflow in `codirex/asm-plugins` that rebuilds `index.json` with `tools/plugin_index.py` when a package is added | Hand-copied SHA-256 and size values can be wrong | A catalog that cannot drift from its packages | A workflow in the catalog repository only | Medium | Proposed |
| I-002 | Sign packages and the catalog index (for example Ed25519 with a public key in the app) | A hostile or compromised catalog can ship any code with a matching checksum | Real trust in the catalog | `data/plugin` verification, key handling, publishing tool, ADR | Medium | Proposed (part of T-010) |
| I-003 | Check for plugin updates in the background and mark the plugins button | Updates are only seen when the catalog screen is opened | People keep plugins current | A periodic fetch of the index, a badge; needs a network policy decision | Low | Proposed |
| I-004 | Show what changed in permissions when a plugin updates | An update can ask for more than the installed version had | Safer updates | Compare `approved` with the new manifest in the install dialog | Medium | Proposed |
| I-005 | Font scale in the layout designer preview | Text size changes with the accessibility setting but the preview cannot show it | Catches layouts that break at large font sizes | Preview renderer option and a toolbar control | Low | Proposed |
| I-006 | Ties to views without an id in the layout designer (generate ids on demand) | Dropping next to a view with no id cannot create a constraint | More natural constraint editing | `domain/layoutdesigner` editing, id generation | Low | Proposed |
| I-007 | Terminal mouse reporting and right-to-left text | Some terminal programs and Arabic output do not work properly | Fuller terminal | `terminal/emulator`, `terminal/view`; the owner asked to stop polishing the terminal for now | Low | Proposed (deferred by the owner) |
| I-008 | Report saves from the layout designer, the drawable editor and the resources manager as file-saved events | Plugins only hear the editor's saves | A plugin sees every change the person makes to a file | Those screens call `AppEvents.shared().fileSaved(path)` after their `AtomicFiles` write | Low | Proposed |
