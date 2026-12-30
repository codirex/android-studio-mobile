package org.codirex.asm.domain.lsp;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.util.List;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;
import org.junit.Test;

/** The IDE's real LSP client against the test server in src/test/resources, on the host's bash. */
public class HelloLsTest {

  @Test(timeout = 60000)
  public void wholeLifeOfTheServer() throws Exception {
    File script = new File("src/test/resources/hello-ls");
    assertTrue(script.isFile());
    Process process =
        new ProcessBuilder("bash", script.getPath(), "--stdio")
            .redirectError(ProcessBuilder.Redirect.INHERIT)
            .start();
    try {
      BlockingQueue<List<Diagnostic>> reports = new LinkedBlockingQueue<>();
      LanguageSession session =
          new LanguageSession(
              process.getInputStream(),
              process.getOutputStream(),
              "file:///project",
              (uri, found) -> reports.add(found));
      Thread reader = new Thread(session::runReadLoop);
      reader.setDaemon(true);
      reader.start();

      session.start().get(10, TimeUnit.SECONDS);
      String uri = "file:///project/a.hello";
      session.open(uri, "hello", 1, "say \"hi\"\n\toops\n");
      List<Diagnostic> found = reports.poll(10, TimeUnit.SECONDS);
      assertEquals(1, found.size());
      assertEquals(1, found.get(0).startLine());
      assertEquals(1, found.get(0).startCharacter());

      session.change(uri, 2, "fine\n");
      assertTrue(reports.poll(10, TimeUnit.SECONDS).isEmpty());

      List<CompletionItem> items = session.completion(uri, 0, 0).get(10, TimeUnit.SECONDS);
      assertEquals(2, items.size());
      assertEquals("asmHello", items.get(0).label());

      session.close(uri);
      assertTrue(reports.poll(10, TimeUnit.SECONDS).isEmpty());

      session.shutdown().get(10, TimeUnit.SECONDS);
      assertTrue(process.waitFor(10, TimeUnit.SECONDS));
      assertEquals(0, process.exitValue());
    } finally {
      process.destroyForcibly();
    }
  }
}
