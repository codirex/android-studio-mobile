import pathlib


def edit(path, pairs):
    p = pathlib.Path(path)
    s = p.read_text()
    for old, new in pairs:
        assert s.count(old) == 1, (path, old[:60], s.count(old))
        s = s.replace(old, new)
    p.write_text(s)


B = "feature/build/src/main/"
edit(
    B + "java/org/codirex/asm/feature/build/BuildFragment.java",
    [
        (
            "import android.os.Bundle;\n",
            "import android.content.ClipData;\n"
            "import android.content.ClipboardManager;\n"
            "import android.content.Context;\n"
            "import android.os.Bundle;\n",
        ),
        (
            "import android.view.ViewGroup;\n",
            "import android.view.ViewGroup;\nimport android.widget.Toast;\n",
        ),
        (
            "import org.codirex.asm.domain.toolchain.BuildReport;\n",
            "import org.codirex.asm.domain.toolchain.BuildProblem;\n"
            "import org.codirex.asm.domain.toolchain.BuildReport;\n",
        ),
        (
            "  private ProblemAdapter adapter;\n",
            "  private ProblemAdapter adapter;\n  private String logText = \"\";\n",
        ),
        (
            "    binding.stop.setOnClickListener(v -> viewModel.stop());\n",
            "    binding.stop.setOnClickListener(v -> viewModel.stop());\n"
            "    binding.copyLog.setOnClickListener(\n"
            "        v -> {\n"
            "          ClipboardManager clipboard =\n"
            "              (ClipboardManager) requireContext().getSystemService(Context.CLIPBOARD_SERVICE);\n"
            "          clipboard.setPrimaryClip(ClipData.newPlainText(\"build\", logText));\n"
            "          Toast.makeText(requireContext(), R.string.build_log_copied, Toast.LENGTH_SHORT).show();\n"
            "        });\n",
        ),
        (
            "    binding.output.setVisibility(unexplained ? View.VISIBLE : View.GONE);\n",
            "    binding.output.setVisibility(unexplained ? View.VISIBLE : View.GONE);\n"
            "    StringBuilder log = new StringBuilder();\n"
            "    if (!report.failure().isEmpty()) {\n"
            "      log.append(report.failure()).append('\\n');\n"
            "    }\n"
            "    for (BuildProblem problem : report.problems()) {\n"
            "      log.append(problem.file()).append(':').append(problem.line()).append(\"  \")\n"
            "          .append(problem.message()).append('\\n');\n"
            "    }\n"
            "    log.append(TextUtils.join(\"\\n\", state.tail()));\n"
            "    logText = log.toString();\n"
            "    binding.copyLog.setVisibility(state.isFinished() ? View.VISIBLE : View.GONE);\n",
        ),
    ],
)
for lang, a, b in (
    ("values", "Copy log", "Build log copied"),
    ("values-ar", "نسخ السجل", "اتنسخ سجل البناء"),
):
    p = pathlib.Path(B + "res/" + lang + "/strings_build_ui.xml")
    p.write_text(
        '<?xml version="1.0" encoding="utf-8"?>\n<resources>\n'
        f'    <string name="build_copy_log">{a}</string>\n'
        f'    <string name="build_log_copied">{b}</string>\n'
        "</resources>\n"
    )
