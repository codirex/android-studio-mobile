package org.codirex.asm.domain.common;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.util.ArrayList;
import java.util.List;
import org.junit.Test;

public class AppEventsTest {

  @Test
  public void savedFilesReachEveryListenerInOrder() {
    AppEvents events = new AppEvents();
    List<String> seen = new ArrayList<>();
    events.onFileSaved(p -> seen.add("a:" + p));
    events.onFileSaved(p -> seen.add("b:" + p));
    events.fileSaved("app/src/Main.java");
    assertEquals(List.of("a:app/src/Main.java", "b:app/src/Main.java"), seen);
  }

  @Test
  public void buildResultsReachTheListeners() {
    AppEvents events = new AppEvents();
    List<Boolean> seen = new ArrayList<>();
    events.onBuildFinished(seen::add);
    events.buildFinished(true);
    events.buildFinished(false);
    assertEquals(List.of(true, false), seen);
  }

  @Test
  public void aStoppedListenerHearsNothingMore() {
    AppEvents events = new AppEvents();
    List<String> seen = new ArrayList<>();
    Runnable stop = events.onFileSaved(seen::add);
    events.fileSaved("one");
    stop.run();
    events.fileSaved("two");
    assertEquals(List.of("one"), seen);
  }

  @Test
  public void aListenerThatThrowsDoesNotStopTheOthersOrTheCaller() {
    AppEvents events = new AppEvents();
    List<String> seen = new ArrayList<>();
    events.onFileSaved(
        p -> {
          throw new IllegalStateException("broken plugin");
        });
    events.onFileSaved(seen::add);
    events.onBuildFinished(
        ok -> {
          throw new IllegalStateException("broken plugin");
        });
    events.fileSaved("x");
    events.buildFinished(true);
    assertEquals(List.of("x"), seen);
  }

  @Test
  public void aListenerMayStopItselfWhileItIsCalled() {
    AppEvents events = new AppEvents();
    List<String> seen = new ArrayList<>();
    Runnable[] stop = new Runnable[1];
    stop[0] =
        events.onFileSaved(
            p -> {
              seen.add(p);
              stop[0].run();
            });
    events.fileSaved("first");
    events.fileSaved("second");
    assertEquals(List.of("first"), seen);
  }

  @Test
  public void aMissingPathIsIgnored() {
    AppEvents events = new AppEvents();
    List<String> seen = new ArrayList<>();
    events.onFileSaved(seen::add);
    events.fileSaved(null);
    assertTrue(seen.isEmpty());
  }

  @Test(expected = IllegalArgumentException.class)
  public void aMissingListenerIsRefused() {
    new AppEvents().onFileSaved(null);
  }

  @Test
  public void theSharedInstanceIsOneObject() {
    assertTrue(AppEvents.shared() == AppEvents.shared());
  }
}
