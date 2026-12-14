import pathlib


def edit(path, pairs):
    p = pathlib.Path(path)
    s = p.read_text()
    for old, new in pairs:
        assert s.count(old) == 1, (path, old[:60], s.count(old))
        s = s.replace(old, new)
    p.write_text(s)


G = "feature/git/src/main/java/org/codirex/asm/feature/git/"

edit(
    G + "GitFragment.java",
    [
        (
            "  private String lastBusy;\n",
            "  private String lastBusy;\n"
            "  private boolean pushAfterCommit;\n"
            "  private int lastTab = R.id.tabChanges;\n",
        ),
        (
            "    binding.tabs.addOnButtonCheckedListener((group, id, checked) -> showTab());\n",
            "    binding.tabs.addOnButtonCheckedListener(\n"
            "        (group, id, checked) -> {\n"
            "          if (!checked) {\n"
            "            return;\n"
            "          }\n"
            "          if (id == R.id.tabBranches) {\n"
            "            // The branches are a sheet, not a list of this screen: go back to the tab we came from.\n"
            "            group.check(lastTab);\n"
            "            new GitBranchesSheet().show(getChildFragmentManager(), \"branches\");\n"
            "            return;\n"
            "          }\n"
            "          lastTab = id;\n"
            "          showTab();\n"
            "        });\n",
        ),
        (
            "    binding.init.setOnClickListener(v -> model.initialise());\n",
            "    binding.init.setOnClickListener(v -> model.initialise());\n"
            "    binding.commitPush.setOnClickListener(\n"
            "        v -> {\n"
            "          pushAfterCommit = true;\n"
            "          model.commit(\n"
            "              String.valueOf(binding.message.getText()),\n"
            "              binding.amend.isChecked(),\n"
            "              binding.signoff.isChecked());\n"
            "        });\n",
        ),
        (
            "    if (\"commit\".equals(lastBusy) && idle && state.error == null) {\n"
            "      binding.message.setText(\"\");\n"
            "      binding.amend.setChecked(false);\n"
            "    }\n",
            "    if (\"commit\".equals(lastBusy) && idle) {\n"
            "      boolean push = pushAfterCommit && state.error == null;\n"
            "      pushAfterCommit = false;\n"
            "      if (state.error == null) {\n"
            "        binding.message.setText(\"\");\n"
            "        binding.amend.setChecked(false);\n"
            "      }\n"
            "      if (push) {\n"
            "        model.push();\n"
            "      }\n"
            "    }\n",
        ),
        (
            "    StringBuilder branch = new StringBuilder(status.isDetached() ? getString(R.string.git_detached) : status.branch());\n"
            "    if (status.ahead() > 0) {\n"
            "      branch.append(\"  ↑\").append(status.ahead());\n"
            "    }\n"
            "    if (status.behind() > 0) {\n"
            "      branch.append(\"  ↓\").append(status.behind());\n"
            "    }\n"
            "    binding.branch.setText(branch);\n",
            "    binding.branch.setText(status.isDetached() ? getString(R.string.git_detached) : status.branch());\n"
            "    StringBuilder counts = new StringBuilder();\n"
            "    if (status.ahead() > 0) {\n"
            "      counts.append(\"↑\").append(status.ahead());\n"
            "    }\n"
            "    if (status.behind() > 0) {\n"
            "      counts.append(counts.length() > 0 ? \" \" : \"\").append(\"↓\").append(status.behind());\n"
            "    }\n"
            "    binding.ahead.setText(counts);\n"
            "    binding.ahead.setVisibility(counts.length() > 0 ? View.VISIBLE : View.GONE);\n",
        ),
        (
            "      binding.branch.setText(\"\");\n",
            "      binding.branch.setText(\"\");\n"
            "      binding.branch.setVisibility(View.GONE);\n"
            "      binding.ahead.setVisibility(View.GONE);\n",
        ),
        (
            "    binding.tabs.setVisibility(View.VISIBLE);\n",
            "    binding.tabs.setVisibility(View.VISIBLE);\n"
            "    binding.branch.setVisibility(View.VISIBLE);\n",
        ),
        (
            "    binding.commit.setEnabled(state.busy == null && ((staged > 0 && message) || amend));\n",
            "    boolean canCommit = state.busy == null && ((staged > 0 && message) || amend);\n"
            "    binding.commit.setEnabled(canCommit);\n"
            "    binding.commitPush.setEnabled(canCommit);\n",
        ),
    ],
)

edit(
    G + "ChangesAdapter.java",
    [
        (
            "    rows.add(new Row(title + \" (\" + entries.size() + \")\", null, entries, staged));\n",
            "    rows.add(new Row(title + \" · \" + entries.size(), null, entries, staged));\n",
        ),
        (
            "    h.binding.action.setText(row.staged ? unstageLabel : stageLabel);\n",
            "    h.binding.action.setIconResource(row.staged ? R.drawable.ic_git_minus : R.drawable.ic_git_plus);\n"
            "    h.binding.action.setContentDescription(row.staged ? unstageLabel : stageLabel);\n",
        ),
    ],
)
