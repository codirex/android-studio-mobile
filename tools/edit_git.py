p='terminal/protocol/src/main/aidl/org/codirex/asm/terminal/protocol/ITerminalService.aidl'
t=open(p).read()
old='''    /**
     * Links the layout of a preview'''
assert old in t
t=t.replace(old,'''    /**
     * Runs {@code git} with {@code arguments} (everything after "git"; only the commands of the git
     * screens are allowed) in {@code directory}, the projects folder of the app or a project directly
     * inside it (ADR-0044). Returns the output, standard error joined, as a socket that ends with the
     * run and has a last line {@code @@ASM|exit|<code>}. {@code token} (may be empty) is an access
     * token for a private repository; {@code input} (may be null) goes to standard input, for a patch.
     * Closing the descriptor stops git. Throws IllegalStateException with the reason if it cannot
     * start, for example because git is not installed, and IllegalArgumentException for a folder or
     * a command that is not allowed.
     */
    ParcelFileDescriptor runGit(String directory, in String[] arguments, String token, String input);

'''+old,1)
open(p,'w').write(t)
p='terminal/service/src/main/java/org/codirex/asm/terminal/service/TerminalBinder.java'
t=open(p).read()
t=t.replace('  private final SetupLauncher setupScript;\n','  private final SetupLauncher setupScript;\n  private final GitLauncher git;\n',1)
t=t.replace('      SetupLauncher setupScript,\n','      SetupLauncher setupScript,\n      GitLauncher git,\n',1)
t=t.replace('    this.setupScript = setupScript;\n','    this.setupScript = setupScript;\n    this.git = git;\n',1)
old='''  @Override
  public String buildOverlay'''
assert old in t
t=t.replace(old,'''  @Override
  public ParcelFileDescriptor runGit(
      String directory, String[] arguments, String token, String input) {
    try {
      return bridge(git.start(directory, java.util.Arrays.asList(arguments), token, input));
    } catch (IOException e) {
      throw new IllegalStateException(e.getMessage(), e);
    }
  }

'''+old,1)
open(p,'w').write(t)
p='terminal/service/src/main/java/org/codirex/asm/terminal/service/TerminalService.java'
t=open(p).read()
old='            new SetupLauncher(getFilesDir()),\n'
assert old in t
t=t.replace(old,old+'            new GitLauncher(getFilesDir()),\n',1)
open(p,'w').write(t)
p='settings.gradle.kts'
t=open(p).read()
t=t.replace('include(":domain:setup")\n','include(":domain:setup")\ninclude(":domain:git")\n',1)
open(p,'w').write(t)
