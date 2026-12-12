import pathlib


def edit(path, pairs):
    p = pathlib.Path(path)
    s = p.read_text()
    for old, new in pairs:
        assert s.count(old) == 1, (path, old)
        s = s.replace(old, new)
    p.write_text(s)


edit(
    "terminal/view/src/main/java/org/codirex/asm/terminal/view/TerminalView.java",
    [
        (
            "  /** The text size in scaled pixels. */\n  public float textSizeSp() {",
            "  /**\n"
            "   * The font of the text; the size of a cell follows it. Use a real monospace font: the\n"
            "   * system's \"monospace\" is a decorative font on some devices, and its letters are spread\n"
            "   * out in the cells.\n"
            "   */\n"
            "  public void setTypeface(Typeface typeface) {\n"
            "    if (typeface == null) {\n"
            "      return;\n"
            "    }\n"
            "    textPaint.setTypeface(typeface);\n"
            "    setTextSizeSp(textSizeSp);\n"
            "  }\n\n"
            "  /** The text size in scaled pixels. */\n  public float textSizeSp() {",
        )
    ],
)

edit(
    "feature/terminal/src/main/java/org/codirex/asm/feature/terminal/TerminalFragment.java",
    [
        (
            "import androidx.annotation.Nullable;\n",
            "import androidx.annotation.Nullable;\nimport androidx.core.content.res.ResourcesCompat;\n",
        ),
        (
            "    float savedSize = settings.getFloat(KEY_TEXT_SIZE, 0f);\n",
            "    binding.terminal.setTypeface(\n"
            "        ResourcesCompat.getFont(\n"
            "            requireContext(), org.codirex.asm.core.ui.R.font.jetbrains_mono_regular));\n"
            "    float savedSize = settings.getFloat(KEY_TEXT_SIZE, 0f);\n",
        ),
    ],
)
