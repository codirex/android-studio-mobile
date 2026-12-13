package org.codirex.asm.terminal.protocol;

import android.os.ParcelFileDescriptor;
import org.codirex.asm.terminal.protocol.IInstallListener;
import org.codirex.asm.terminal.protocol.ITerminalListener;

/** The terminal service as the UI process sees it (ADR-0024). */
interface ITerminalService {
    /** Whether the userland (the shell and the packages) is installed. */
    boolean isUserlandInstalled();

    /**
     * Downloads and installs the userland, reporting to {@code listener}. If it is installed, only
     * {@code onDone} is called. Several calls at the same time share one installation.
     */
    void installUserland(IInstallListener listener);

    /** Stops a running installation; its listeners get {@code onFailed("CANCELLED", ...)}. */
    void cancelInstall();

    /**
     * Opens a session running the login shell in {@code directory} (the home directory if it is
     * empty or does not exist) and returns its id. Throws IllegalStateException with the reason if
     * the shell cannot start, for example because the userland is not installed.
     */
    int openSession(String directory, int rows, int columns);

    /** The ids of the sessions that exist, oldest first. */
    int[] sessionIds();

    /**
     * Starts delivering a session's output to {@code listener}: first the part of it from
     * {@code fromOffset} on that the service still has, then everything new. Throws
     * IllegalArgumentException for an unknown session.
     */
    void attach(int session, ITerminalListener listener, long fromOffset);

    void detach(int session, ITerminalListener listener);

    /** Input, as typed: Ctrl-C is the byte 3. Ignored for a session that is gone. */
    void write(int session, in byte[] data);

    void resize(int session, int rows, int columns);

    /** Sends a signal to the process group of the session. */
    void signal(int session, int signal);

    /** Ends the session if it runs and forgets it. */
    void closeSession(int session);

    /**
     * Starts the language server of {@code language} ("java") for the workspace named by
     * {@code workspaceKey} (letters, digits, dot, dash, underscore) and returns a socket: the
     * protocol of the server in both directions, with the server's standard input and output
     * behind it (ADR-0031). Closing it stops the server. Throws IllegalStateException with the
     * reason if the server cannot start, for example because it is not installed.
     */
    ParcelFileDescriptor openLanguageServer(String language, String workspaceKey);

    /**
     * Runs the Gradle task {@code task} (a task name or path such as ":app:assembleDebug") in the
     * project folder {@code projectDirectory} and returns a socket that delivers the build's
     * output, standard output and error together, in plain console form (ADR-0032). The socket
     * ends when the build does; closing it earlier stops the build. Throws IllegalStateException
     * with the reason if it cannot start, for example because Gradle is not installed, and
     * IllegalArgumentException for a task name or folder that is not allowed.
     */
    ParcelFileDescriptor runGradle(String projectDirectory, String task);

    /**
     * As {@code runGradle}, with the options the settings of the app choose (ADR-0046): Gradle
     * arguments such as {@code --offline} and {@code -Dorg.gradle.jvmargs=-Xmx2048m}, and the
     * instructions {@code asm.jdk=21} and {@code asm.wrapper=off}. Only the options that {@code
     * GradleRunOptions.isAllowed} accepts run; any other makes IllegalArgumentException.
     */
    ParcelFileDescriptor runGradleWithOptions(
            String projectDirectory, String task, in String[] options);

    /**
     * Runs the first-run setup script (ADR-0043) with the environment of the terminal and returns
     * its output as a socket: the markers {@code @@ASM|n|start|done|fail} and the log. Closing the
     * descriptor stops the script.
     */
    ParcelFileDescriptor runSetup(String script);

    /**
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

    /**
     * Runs a native analysis tool of the userland (ADR-0045; {@code arguments[0]} names it, for
     * example "clang-tidy") in {@code projectDirectory}, a project directly inside the projects
     * folder of the app. Returns the output, standard error joined, as a socket that ends with the
     * run and has a last line {@code @@ASM|exit|<code>}. Closing the descriptor stops the tool.
     * Throws IllegalStateException with the reason if it cannot start, for example because it is
     * not installed, and IllegalArgumentException for a folder or a tool that is not allowed.
     */
    ParcelFileDescriptor runNativeTool(String projectDirectory, in String[] arguments);

    /**
     * Links the layout of a preview into an overlay package (ADR-0040): compiles the {@code res}
     * folder of {@code workDirectory} (a folder directly inside the preview cache of the app) and
     * links it to {@code overlay.apk} there, on top of the framework and of {@code baseApk} (an
     * APK built in a project of the app). Returns an empty string on success, else what aapt2 said.
     * Throws IllegalArgumentException for a folder or an APK that is not allowed.
     */
    String buildOverlay(String workDirectory, String baseApk);
}
