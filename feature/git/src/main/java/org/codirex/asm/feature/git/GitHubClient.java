package org.codirex.asm.feature.git;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import org.codirex.asm.domain.git.GitHubApi;

/** Creates repositories on GitHub with an access token (blocking: call it off the main thread). */
final class GitHubClient {

  /** The address of the new repository, or the reason it could not be made. */
  static final class Result {
    final String url;
    final String error;

    Result(String url, String error) {
      this.url = url;
      this.error = error;
    }
  }

  private GitHubClient() {}

  static Result createRepository(String token, String name, boolean isPrivate) {
    HttpURLConnection connection = null;
    try {
      byte[] body = GitHubApi.createRepoBody(name, isPrivate).getBytes(StandardCharsets.UTF_8);
      connection = (HttpURLConnection) new URL("https://api.github.com/user/repos").openConnection();
      connection.setRequestMethod("POST");
      connection.setConnectTimeout(15000);
      connection.setReadTimeout(30000);
      connection.setDoOutput(true);
      connection.setRequestProperty("Authorization", "Bearer " + token);
      connection.setRequestProperty("Accept", "application/vnd.github+json");
      connection.setRequestProperty("X-GitHub-Api-Version", "2022-11-28");
      connection.setRequestProperty("User-Agent", "AndroidStudioMobile");
      connection.setRequestProperty("Content-Type", "application/json");
      try (OutputStream out = connection.getOutputStream()) {
        out.write(body);
      }
      int code = connection.getResponseCode();
      String text = read(code >= 400 ? connection.getErrorStream() : connection.getInputStream());
      if (code == 201) {
        String url = GitHubApi.parseCloneUrl(text);
        return url != null ? new Result(url, null) : new Result(null, "GitHub gave no address");
      }
      String message = GitHubApi.parseMessage(text);
      return new Result(null, "GitHub " + code + (message == null ? "" : ": " + message));
    } catch (IOException | RuntimeException e) {
      return new Result(null, String.valueOf(e.getMessage()));
    } finally {
      if (connection != null) {
        connection.disconnect();
      }
    }
  }

  private static String read(InputStream in) throws IOException {
    if (in == null) {
      return "";
    }
    try (InputStream stream = in) {
      ByteArrayOutputStream out = new ByteArrayOutputStream();
      byte[] buffer = new byte[4096];
      int count;
      while ((count = stream.read(buffer)) >= 0 && out.size() < 1024 * 1024) {
        out.write(buffer, 0, count);
      }
      return new String(out.toByteArray(), StandardCharsets.UTF_8);
    }
  }
}
