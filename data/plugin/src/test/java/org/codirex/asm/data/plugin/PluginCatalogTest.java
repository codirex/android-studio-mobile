package org.codirex.asm.data.plugin;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.io.ByteArrayInputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;
import org.codirex.asm.domain.plugin.PluginException;
import org.codirex.asm.domain.plugin.PluginIndex;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

public final class PluginCatalogTest {

  @Rule public final TemporaryFolder tmp = new TemporaryFolder();

  private static final class FakeSource implements HttpSource {
    final Map<String, byte[]> files = new HashMap<>();
    final java.util.List<String> opened = new java.util.ArrayList<>();
    boolean announceLength = true;
    private long length = -1;

    @Override
    public InputStream open(String url) throws IOException {
      opened.add(url);
      byte[] body = files.get(url);
      if (body == null) {
        throw new IOException("the server answered 404");
      }
      length = announceLength ? body.length : -1;
      return new ByteArrayInputStream(body);
    }

    @Override
    public long length() {
      return length;
    }
  }

  private static byte[] bytes(String s) {
    return s.getBytes(StandardCharsets.UTF_8);
  }

  private String sha(byte[] data) throws IOException {
    File f = tmp.newFile();
    try (FileOutputStream out = new FileOutputStream(f)) {
      out.write(data);
    }
    return Hashes.sha256(f);
  }

  private String index(String url, String sha, long size) {
    return "{\"plugins\":[{\"id\":\"com.example.hello\",\"name\":\"Hello\",\"version\":\"1.2.0\","
        + "\"url\":\"" + url + "\",\"sha256\":\"" + sha + "\",\"size\":" + size + "}]}";
  }

  @Test
  public void readsTheIndex() throws Exception {
    FakeSource source = new FakeSource();
    source.files.put("https://x.test/index.json", bytes(index("https://x.test/h.asmext", "a".repeat(64), 5)));
    PluginIndex parsed = new PluginCatalog(source).fetchIndex("https://x.test/index.json");
    assertEquals(1, parsed.entries().size());
    assertEquals("com.example.hello", parsed.entries().get(0).id());
  }

  @Test
  public void aPlainHttpCatalogAddressIsRefusedBeforeAnyRequest() throws Exception {
    FakeSource source = new FakeSource();
    try {
      new PluginCatalog(source).fetchIndex("http://x.test/index.json");
      fail();
    } catch (PluginException expected) {
      assertTrue(source.opened.isEmpty());
    }
  }

  @Test
  public void anIndexThatIsTooLargeIsRefused() throws Exception {
    FakeSource source = new FakeSource();
    source.files.put("https://x.test/index.json", new byte[1024 * 1024 + 10]);
    try {
      new PluginCatalog(source).fetchIndex("https://x.test/index.json");
      fail();
    } catch (PluginException expected) {
      assertTrue(expected.getMessage().contains("larger"));
    }
  }

  @Test
  public void aBrokenIndexIsExplained() throws Exception {
    FakeSource source = new FakeSource();
    source.files.put("https://x.test/index.json", bytes("not json"));
    try {
      new PluginCatalog(source).fetchIndex("https://x.test/index.json");
      fail();
    } catch (PluginException expected) {
      assertTrue(expected.getMessage().contains("JSON"));
    }
  }

  @Test
  public void aServerErrorSurfacesAsAnIoError() throws Exception {
    try {
      new PluginCatalog(new FakeSource()).fetchIndex("https://x.test/index.json");
      fail();
    } catch (IOException expected) {
      assertTrue(expected.getMessage().contains("404"));
    }
  }

  private PluginIndex.Entry entry(FakeSource source, byte[] package_, String sha, long size) throws Exception {
    source.files.put("https://x.test/index.json", bytes(index("https://x.test/h.asmext", sha, size)));
    source.files.put("https://x.test/h.asmext", package_);
    return new PluginCatalog(source).fetchIndex("https://x.test/index.json").entries().get(0);
  }

  @Test
  public void downloadsAndChecksThePackage() throws Exception {
    FakeSource source = new FakeSource();
    byte[] data = bytes("the package");
    PluginIndex.Entry entry = entry(source, data, sha(data), data.length);
    File dir = tmp.newFolder("downloads");
    long[] last = new long[2];
    File file =
        new PluginCatalog(source).download(entry, dir, (r, t) -> { last[0] = r; last[1] = t; }, () -> false);
    assertEquals(data.length, file.length());
    assertEquals("com.example.hello-1.2.0.asmext", file.getName());
    assertEquals(data.length, last[0]);
    assertEquals(data.length, last[1]);
    assertEquals(1, dir.listFiles().length);
  }

  @Test
  public void aPackageThatDoesNotMatchTheChecksumIsDeleted() throws Exception {
    FakeSource source = new FakeSource();
    byte[] data = bytes("the package");
    PluginIndex.Entry entry = entry(source, data, "b".repeat(64), data.length);
    File dir = tmp.newFolder("downloads");
    try {
      new PluginCatalog(source).download(entry, dir, (r, t) -> {}, () -> false);
      fail();
    } catch (PluginException expected) {
      assertTrue(expected.getMessage().contains("checksum"));
      assertEquals(0, dir.listFiles().length);
    }
  }

  @Test
  public void aPackageOfTheWrongSizeIsDeleted() throws Exception {
    FakeSource source = new FakeSource();
    byte[] data = bytes("the package");
    PluginIndex.Entry entry = entry(source, data, sha(data), data.length + 3);
    File dir = tmp.newFolder("downloads");
    try {
      new PluginCatalog(source).download(entry, dir, (r, t) -> {}, () -> false);
      fail();
    } catch (PluginException expected) {
      assertEquals(0, dir.listFiles().length);
    }
  }

  @Test
  public void cancellingStopsAndLeavesNothing() throws Exception {
    FakeSource source = new FakeSource();
    byte[] data = new byte[200_000];
    PluginIndex.Entry entry = entry(source, data, sha(data), data.length);
    File dir = tmp.newFolder("downloads");
    try {
      new PluginCatalog(source).download(entry, dir, (r, t) -> {}, () -> true);
      fail();
    } catch (PluginException expected) {
      assertEquals("cancelled", expected.getMessage());
      assertEquals(0, dir.listFiles().length);
    }
  }

  @Test
  public void aPackageBiggerThanTheLimitStopsWithoutSizeInTheCatalog() throws Exception {
    FakeSource source = new FakeSource();
    byte[] data = new byte[(32 << 20) + 1024];
    PluginIndex.Entry entry = entry(source, data, "c".repeat(64), 0);
    File dir = tmp.newFolder("downloads");
    try {
      new PluginCatalog(source).download(entry, dir, (r, t) -> {}, () -> false);
      fail();
    } catch (PluginException expected) {
      assertTrue(expected.getMessage().contains("larger"));
      assertEquals(0, dir.listFiles().length);
    }
  }

  @Test
  public void anEntryThatNeedsANewerApiIsNotDownloaded() throws Exception {
    FakeSource source = new FakeSource();
    source.files.put(
        "https://x.test/index.json",
        bytes(
            "{\"plugins\":[{\"id\":\"com.example.new\",\"name\":\"New\",\"version\":\"1.0.0\","
                + "\"minApi\":99,\"url\":\"https://x.test/n.asmext\",\"sha256\":\"" + "d".repeat(64) + "\"}]}"));
    PluginIndex.Entry entry = new PluginCatalog(source).fetchIndex("https://x.test/index.json").entries().get(0);
    try {
      new PluginCatalog(source).download(entry, tmp.newFolder("d"), (r, t) -> {}, () -> false);
      fail();
    } catch (PluginException expected) {
      assertFalse(source.opened.contains("https://x.test/n.asmext"));
    }
  }

  @Test
  public void acceptableAddresses() {
    assertTrue(PluginCatalog.isAcceptableAddress("https://raw.githubusercontent.com/a/b/main/index.json"));
    assertFalse(PluginCatalog.isAcceptableAddress("http://x.test/i.json"));
    assertFalse(PluginCatalog.isAcceptableAddress("https://"));
    assertFalse(PluginCatalog.isAcceptableAddress("https://x.test/a b"));
    assertFalse(PluginCatalog.isAcceptableAddress(null));
    assertFalse(PluginCatalog.isAcceptableAddress("file:///etc/passwd"));
  }
}
