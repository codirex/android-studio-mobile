import pathlib


def edit(path, pairs):
    p = pathlib.Path(path)
    s = p.read_text()
    for old, new in pairs:
        assert s.count(old) == 1, (path, old)
        s = s.replace(old, new)
    p.write_text(s)


edit(
    "data/project/src/main/java/org/codirex/asm/data/project/FileProjectRepository.java",
    [
        (
            "  /** Returns the project in {@code dir}, or null if the folder has no metadata (not a project). */\n"
            "  private Project read(File dir) throws IOException, ProjectException {\n"
            "    File metadata = new File(dir, METADATA_PATH);\n"
            "    if (!metadata.isFile()) {\n"
            "      return null;\n"
            "    }\n",
            "  /**\n"
            "   * Returns the project in {@code dir}. A folder without metadata that has files in it (a\n"
            "   * repository that was cloned, or copied here) is taken in as a project: the metadata is\n"
            "   * written from what its Gradle files say. An empty or hidden folder, or one whose name is not\n"
            "   * a project name, is not a project, and null is returned.\n"
            "   */\n"
            "  private Project read(File dir) throws IOException, ProjectException {\n"
            "    File metadata = new File(dir, METADATA_PATH);\n"
            "    if (!metadata.isFile()) {\n"
            "      return adopt(dir, metadata);\n"
            "    }\n",
        ),
        (
            "  private static ProjectException storage(String message, IOException cause) {",
            "  private Project adopt(File dir, File metadata) throws IOException {\n"
            "    String name = dir.getName();\n"
            "    String[] entries = dir.list();\n"
            "    if (name.startsWith(\".\")\n"
            "        || !ProjectName.validate(name).isValid()\n"
            "        || entries == null\n"
            "        || entries.length == 0) {\n"
            "      return null;\n"
            "    }\n"
            "    ProjectSpec spec =\n"
            "        new ProjectSpec(\n"
            "            ProjectName.of(name),\n"
            "            PackageName.of(ProjectInference.packageName(dir)),\n"
            "            ProjectInference.type(dir));\n"
            "    Project project = new Project(spec, clock.getAsLong());\n"
            "    files.writeText(metadata, serialize(project));\n"
            "    keepOutOfGit(dir);\n"
            "    return project;\n"
            "  }\n"
            "\n"
            "  /** The metadata folder is the IDE's, not the repository's: a cloned project ignores it. */\n"
            "  private void keepOutOfGit(File dir) {\n"
            "    if (!new File(dir, \".git\").isDirectory()) {\n"
            "      return;\n"
            "    }\n"
            "    File exclude = new File(dir, \".git/info/exclude\");\n"
            "    try {\n"
            "      if (!exclude.getParentFile().isDirectory() && !exclude.getParentFile().mkdirs()) {\n"
            "        return;\n"
            "      }\n"
            "      String current = exclude.isFile() ? files.readText(exclude) : \"\";\n"
            "      for (String line : current.split(\"\\n\")) {\n"
            "        if (line.trim().equals(\".asm/\")) {\n"
            "          return;\n"
            "        }\n"
            "      }\n"
            "      String separator = current.isEmpty() || current.endsWith(\"\\n\") ? \"\" : \"\\n\";\n"
            "      files.writeText(exclude, current + separator + \".asm/\\n\");\n"
            "    } catch (IOException e) {\n"
            "      // Only the Git screen would list the folder as new; the project itself is fine.\n"
            "    }\n"
            "  }\n"
            "\n"
            "  private static ProjectException storage(String message, IOException cause) {",
        ),
    ],
)
