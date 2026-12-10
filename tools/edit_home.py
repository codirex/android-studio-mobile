import pathlib
def edit(path, pairs):
    p = pathlib.Path(path); s = p.read_text()
    for old, new in pairs:
        assert s.count(old) == 1, (path, old)
        s = s.replace(old, new)
    p.write_text(s)
edit("app/src/main/res/layout/activity_main.xml", [
('    <FrameLayout\n        android:layout_width="match_parent"\n        android:layout_height="3dp">',
 '    <FrameLayout\n        android:id="@+id/toolbar_line"\n        android:layout_width="match_parent"\n        android:layout_height="3dp">')])
edit("app/src/main/java/org/codirex/asm/MainActivity.java", [
("    getSupportFragmentManager().addOnBackStackChangedListener(this::updateUpButton);\n",
 """    getSupportFragmentManager().addOnBackStackChangedListener(this::updateUpButton);
    // The home screen draws its own header (the design has no toolbar there); the rest keep it.
    getSupportFragmentManager()
        .registerFragmentLifecycleCallbacks(
            new androidx.fragment.app.FragmentManager.FragmentLifecycleCallbacks() {
              @Override
              public void onFragmentStarted(
                  androidx.fragment.app.FragmentManager manager, Fragment fragment) {
                if (fragment.getId() == R.id.container) {
                  setHomeChrome(fragment instanceof ProjectListFragment);
                }
              }
            },
            false);
"""),
("  private void showSettings() {", "  @Override\n  public void showSettings() {"),
("  private void updateUpButton() {",
 """  /** Hides the toolbar and the line under it on the home screen, shows them elsewhere. */
  private void setHomeChrome(boolean home) {
    int visibility = home ? View.GONE : View.VISIBLE;
    binding.toolbar.setVisibility(visibility);
    binding.toolbarLine.setVisibility(visibility);
  }

  private void updateUpButton() {""")])
