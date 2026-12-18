package org.codirex.asm.core.storage.provider;

import org.codirex.asm.core.storage.R;

import android.database.Cursor;
import android.system.ErrnoException;
import android.system.Os;
import android.system.OsConstants;
import android.database.MatrixCursor;
import android.net.Uri;
import android.os.CancellationSignal;
import android.os.ParcelFileDescriptor;
import android.provider.DocumentsContract;
import android.provider.DocumentsProvider;
import android.webkit.MimeTypeMap;
import java.io.File;
import java.io.FileNotFoundException;
import java.io.IOException;
import java.util.Arrays;
import java.util.Comparator;

/**
 * Exposes ASM project files through Android's Storage Access Framework.
 *
 * <p>Only files below {@code files/projects} are visible. Application databases,
 * credentials, toolchains and other private app data are never exposed.
 */
public final class AsmDocumentsProvider extends DocumentsProvider {

  public static final String AUTHORITY = "org.codirex.asm.documents";
  private static final String ROOT_ID = "projects";
  private static final String[] DEFAULT_ROOT_PROJECTION = {
      DocumentsContract.Root.COLUMN_ROOT_ID,
      DocumentsContract.Root.COLUMN_DOCUMENT_ID,
      DocumentsContract.Root.COLUMN_TITLE,
      DocumentsContract.Root.COLUMN_FLAGS,
      DocumentsContract.Root.COLUMN_MIME_TYPES,
      DocumentsContract.Root.COLUMN_ICON
  };
  private static final String[] DEFAULT_DOCUMENT_PROJECTION = {
      DocumentsContract.Document.COLUMN_DOCUMENT_ID,
      DocumentsContract.Document.COLUMN_DISPLAY_NAME,
      DocumentsContract.Document.COLUMN_MIME_TYPE,
      DocumentsContract.Document.COLUMN_FLAGS,
      DocumentsContract.Document.COLUMN_SIZE,
      DocumentsContract.Document.COLUMN_LAST_MODIFIED
  };

  private File projectsRoot;
  private String canonicalProjectsRoot;

  @Override
  public boolean onCreate() {
    File files = getContext().getFilesDir();
    projectsRoot = new File(files, "projects");
    if (!projectsRoot.exists() && !projectsRoot.mkdirs()) {
      return false;
    }
    try {
      // Trust the canonical root while allowing system-level aliases above it.
      android.system.StructStat rootStat = Os.lstat(projectsRoot.getPath());
      if ((rootStat.st_mode & OsConstants.S_IFMT) == OsConstants.S_IFLNK
          || (rootStat.st_mode & OsConstants.S_IFMT) != OsConstants.S_IFDIR) {
        return false;
      }
      canonicalProjectsRoot = projectsRoot.getCanonicalPath();
      return true;
    } catch (IOException | ErrnoException e) {
      return false;
    }
  }

  @Override
  public Cursor queryRoots(String[] projection) {
    MatrixCursor cursor = new MatrixCursor(
        projection == null ? DEFAULT_ROOT_PROJECTION : projection);
    if (!projectsRoot.isDirectory()) {
      return cursor;
    }
    MatrixCursor.RowBuilder row = cursor.newRow();
    add(cursor, row, DocumentsContract.Root.COLUMN_ROOT_ID, ROOT_ID);
    add(cursor, row, DocumentsContract.Root.COLUMN_DOCUMENT_ID, ROOT_ID);
    add(cursor, row, DocumentsContract.Root.COLUMN_TITLE,
        getContext().getString(R.string.asm_projects));
    add(cursor, row, DocumentsContract.Root.COLUMN_FLAGS,
        DocumentsContract.Root.FLAG_SUPPORTS_CREATE);
    add(cursor, row, DocumentsContract.Root.COLUMN_MIME_TYPES, "*/*");
    add(cursor, row, DocumentsContract.Root.COLUMN_ICON, R.drawable.ic_asm_storage);
    return cursor;
  }

  @Override
  public Cursor queryDocument(String documentId, String[] projection)
      throws FileNotFoundException {
    File file = resolve(documentId);
    MatrixCursor cursor = new MatrixCursor(
        projection == null ? DEFAULT_DOCUMENT_PROJECTION : projection);
    includeDocument(cursor, file, documentId);
    return cursor;
  }

  @Override
  public Cursor queryChildDocuments(
      String parentDocumentId, String[] projection, String sortOrder)
      throws FileNotFoundException {
    File parent = resolve(parentDocumentId);
    if (!parent.isDirectory()) {
      throw new FileNotFoundException("Not a directory: " + parentDocumentId);
    }
    MatrixCursor cursor = new MatrixCursor(
        projection == null ? DEFAULT_DOCUMENT_PROJECTION : projection);
    cursor.setNotificationUri(
        getContext().getContentResolver(),
        DocumentsContract.buildChildDocumentsUri(AUTHORITY, parentDocumentId));
    File[] children = parent.listFiles();
    if (children == null) {
      return cursor;
    }
    Arrays.sort(children, Comparator.comparing(File::getName,
        String.CASE_INSENSITIVE_ORDER));
    for (File child : children) {
      if (".asm".equals(child.getName())) {
        continue;
      }
      try {
        String id = documentIdFor(child);
        includeDocument(cursor, child, id);
      } catch (FileNotFoundException unsafeEntry) {
        // Ignore symlinks and entries that cannot be represented safely.
      }
    }
    return cursor;
  }

  @Override
  public ParcelFileDescriptor openDocument(
      String documentId, String mode, CancellationSignal signal)
      throws FileNotFoundException {
    File file = resolve(documentId);
    if (!file.isFile()) {
      throw new FileNotFoundException("Not a file: " + documentId);
    }
    if (signal != null && signal.isCanceled()) {
      throw new android.os.OperationCanceledException();
    }
    return ParcelFileDescriptor.open(file, ParcelFileDescriptor.parseMode(mode));
  }

  @Override
  public String createDocument(
      String parentDocumentId, String mimeType, String displayName)
      throws FileNotFoundException {
    File parent = resolve(parentDocumentId);
    if (!parent.isDirectory() || !isValidName(displayName)) {
      throw new FileNotFoundException("Invalid parent or display name");
    }
    File target = new File(parent, displayName);
    try {
      ensureInsideRoot(target);
      boolean created;
      if (DocumentsContract.Document.MIME_TYPE_DIR.equals(mimeType)) {
        created = target.mkdir();
      } else {
        created = target.createNewFile();
      }
      if (!created) {
        throw new FileNotFoundException("Could not create " + displayName);
      }
      notifyChanged(parentDocumentId);
      return documentIdFor(target);
    } catch (IOException e) {
      throw new FileNotFoundException(e.getMessage());
    }
  }

  @Override
  public void deleteDocument(String documentId) throws FileNotFoundException {
    File target = resolve(documentId);
    if (target.equals(projectsRoot)) {
      throw new FileNotFoundException("The projects root cannot be deleted");
    }
    if (!deleteRecursively(target)) {
      throw new FileNotFoundException("Could not delete " + documentId);
    }
    notifyChanged(parentId(documentId));
  }

  @Override
  public String renameDocument(String documentId, String displayName)
      throws FileNotFoundException {
    File source = resolve(documentId);
    if (source.equals(projectsRoot) || !isValidName(displayName)) {
      throw new FileNotFoundException("Invalid rename");
    }
    File parent = source.getParentFile();
    File target = new File(parent, displayName);
    try {
      ensureInsideRoot(target);
    } catch (IOException e) {
      throw new FileNotFoundException("Invalid rename destination: " + e.getMessage());
    }
    if (target.exists() || !source.renameTo(target)) {
      throw new FileNotFoundException("Could not rename " + documentId);
    }
    notifyChanged(parentId(documentId));
    return documentIdFor(target);
  }

  @Override
  public boolean isChildDocument(String parentDocumentId, String documentId) {
    try {
      File parent = resolve(parentDocumentId);
      File child = resolve(documentId);
      String prefix = parent.getCanonicalPath() + File.separator;
      return child.getCanonicalPath().startsWith(prefix);
    } catch (IOException | SecurityException e) {
      return false;
    }
  }

  private void includeDocument(MatrixCursor cursor, File file, String documentId) {
    boolean directory = file.isDirectory();
    int flags = 0;
    if (!file.equals(projectsRoot)) {
      flags |= DocumentsContract.Document.FLAG_SUPPORTS_DELETE
          | DocumentsContract.Document.FLAG_SUPPORTS_RENAME;
    }
    if (directory) {
      flags |= DocumentsContract.Document.FLAG_DIR_SUPPORTS_CREATE;
    } else {
      // Writes are implemented by openDocument(); copy and move are intentionally
      // not advertised because this provider does not override those operations.
      flags |= DocumentsContract.Document.FLAG_SUPPORTS_WRITE;
    }
    MatrixCursor.RowBuilder row = cursor.newRow();
    add(cursor, row, DocumentsContract.Document.COLUMN_DOCUMENT_ID, documentId);
    add(cursor, row, DocumentsContract.Document.COLUMN_DISPLAY_NAME, file.getName());
    add(cursor, row, DocumentsContract.Document.COLUMN_MIME_TYPE,
        directory ? DocumentsContract.Document.MIME_TYPE_DIR : mimeType(file));
    add(cursor, row, DocumentsContract.Document.COLUMN_FLAGS, flags);
    add(cursor, row, DocumentsContract.Document.COLUMN_SIZE, directory ? null : file.length());
    add(cursor, row, DocumentsContract.Document.COLUMN_LAST_MODIFIED, file.lastModified());
  }

  private File resolve(String documentId) throws FileNotFoundException {
    if (documentId == null || !(ROOT_ID.equals(documentId)
        || documentId.startsWith(ROOT_ID + "/"))) {
      throw new FileNotFoundException("Unknown document: " + documentId);
    }
    String relative = ROOT_ID.equals(documentId)
        ? "" : documentId.substring(ROOT_ID.length() + 1);
    for (String segment : relative.split("/")) {
      if (".asm".equals(segment)) {
        throw new FileNotFoundException("Project metadata is not accessible");
      }
    }
    File candidate = relative.isEmpty() ? projectsRoot : new File(projectsRoot, relative);
    try {
      ensureInsideRoot(candidate);
      return candidate;
    } catch (IOException | SecurityException e) {
      throw new FileNotFoundException("Document is outside the projects root");
    }
  }

  private void ensureInsideRoot(File file) throws IOException {
    if (canonicalProjectsRoot == null) {
      throw new SecurityException("Projects root is unavailable");
    }

    // Android may expose app storage through a system-level alias above this root.
    // Keep document IDs lexical and relative to projectsRoot, but validate resolved
    // descendants against the canonical root instead of comparing absolute paths.
    String absoluteRoot = projectsRoot.getAbsolutePath();
    String absolutePath = file.getAbsolutePath();
    if (!absolutePath.equals(absoluteRoot)
        && !absolutePath.startsWith(absoluteRoot + File.separator)) {
      throw new SecurityException("Path is outside projects root");
    }

    String relative = absolutePath.equals(absoluteRoot)
        ? "" : absolutePath.substring(absoluteRoot.length() + 1);
    if (relative.isEmpty()) {
      if (!file.getCanonicalPath().equals(canonicalProjectsRoot)) {
        throw new SecurityException("Projects root changed");
      }
      return;
    }

    String[] segments = relative.split(java.util.regex.Pattern.quote(File.separator), -1);
    StringBuilder expectedCanonical = new StringBuilder(canonicalProjectsRoot);
    for (String segment : segments) {
      if (segment.isEmpty() || ".".equals(segment) || "..".equals(segment)) {
        throw new SecurityException("Invalid project path segment");
      }
      expectedCanonical.append(File.separator).append(segment);
    }

    // A symlink below projectsRoot changes this expected canonical location.
    // System aliases above the root are already represented by canonicalProjectsRoot.
    if (!file.getCanonicalPath().equals(expectedCanonical.toString())) {
      throw new SecurityException("Symlinks and traversal are not allowed in projects");
    }
  }

  private String documentIdFor(File file) throws FileNotFoundException {
    try {
      ensureInsideRoot(file);
      String root = projectsRoot.getAbsolutePath();
      String path = file.getAbsolutePath();
      if (!path.startsWith(root + File.separator)) {
        throw new FileNotFoundException("Document is outside projects root");
      }
      return ROOT_ID + "/" + path.substring(root.length() + 1)
          .replace(File.separatorChar, '/');
    } catch (IOException | SecurityException e) {
      throw new FileNotFoundException("Document is not a safe project entry");
    }
  }

  private static boolean isValidName(String name) {
    return name != null && !name.isEmpty() && !name.equals(".") && !name.equals("..")
        && !name.equals(".asm") && name.indexOf('/') < 0 && name.indexOf('\\') < 0;
  }

  private static String mimeType(File file) {
    String extension = MimeTypeMap.getFileExtensionFromUrl(file.getName());
    String type = MimeTypeMap.getSingleton().getMimeTypeFromExtension(extension);
    return type == null ? "application/octet-stream" : type;
  }

  private boolean deleteRecursively(File file) {
    final android.system.StructStat stat;
    try {
      // lstat inspects the directory entry itself instead of following a symlink.
      stat = Os.lstat(file.getPath());
    } catch (ErrnoException e) {
      return false;
    }

    if ((stat.st_mode & OsConstants.S_IFMT) == OsConstants.S_IFLNK) {
      // File.delete() unlinks the symlink; it does not delete its target.
      return file.delete();
    }

    try {
      ensureInsideRoot(file);
    } catch (IOException | SecurityException e) {
      return false;
    }

    if ((stat.st_mode & OsConstants.S_IFMT) == OsConstants.S_IFDIR) {
      File[] children = file.listFiles();
      if (children == null) {
        return false;
      }
      for (File child : children) {
        if (!deleteRecursively(child)) {
          return false;
        }
      }
    }
    return file.delete();
  }

  private static String parentId(String documentId) {
    int slash = documentId.lastIndexOf('/');
    return slash < ROOT_ID.length() ? ROOT_ID : documentId.substring(0, slash);
  }

  private static void add(
      MatrixCursor cursor, MatrixCursor.RowBuilder row, String column, Object value) {
    // DocumentsUI may request a projection containing only a subset of the columns.
    if (cursor.getColumnIndex(column) >= 0) {
      row.add(column, value);
    }
  }

  private void notifyChanged(String parentDocumentId) {
    Uri uri = DocumentsContract.buildChildDocumentsUri(AUTHORITY, parentDocumentId);
    getContext().getContentResolver().notifyChange(uri, null);
  }
}
