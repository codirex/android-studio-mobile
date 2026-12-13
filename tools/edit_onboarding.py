import pathlib


def t(text):
    # The text of a block starts on the line after the quotes.
    return text[1:]


def edit(path, pairs):
    p = pathlib.Path(path)
    s = p.read_text()
    for old, new in pairs:
        assert s.count(old) == 1, (path, old[:70], s.count(old))
        s = s.replace(old, new)
    p.write_text(s)


F = "feature/onboarding/src/main/java/org/codirex/asm/feature/onboarding/OnboardingFragment.java"
edit(
    F,
    [
        (
            t('''
import android.content.Intent;
'''),
            t('''
import android.content.Intent;
import android.content.res.ColorStateList;
'''),
        ),
        (
            t('''
import android.widget.TextView;
'''),
            t('''
'''),
        ),
        (
            t('''
import androidx.fragment.app.Fragment;
'''),
            t('''
import androidx.core.widget.ImageViewCompat;
import androidx.fragment.app.Fragment;
'''),
        ),
        (
            t('''
import org.codirex.asm.feature.onboarding.databinding.OnbRowBinding;
'''),
            t('''
import org.codirex.asm.feature.onboarding.databinding.OnbRowBinding;
import org.codirex.asm.feature.onboarding.databinding.OnbStepBinding;
'''),
        ),
        (
            t('''
      dot.setBackgroundColor(
          MaterialColors.getColor(
              dot,
              i == page
                  ? android.R.attr.colorPrimary
                  : com.google.android.material.R.attr.colorOutlineVariant));
'''),
            t('''
      dot.setBackgroundResource(R.drawable.bg_onb_dot);
      dot.setBackgroundTintList(
          ColorStateList.valueOf(
              MaterialColors.getColor(
                  dot,
                  i == page
                      ? android.R.attr.colorPrimary
                      : com.google.android.material.R.attr.colorOutlineVariant)));
'''),
        ),
        (
            t('''
    feature(page.featureCode, R.string.onb_feature_code, R.string.onb_feature_code_body);
    feature(page.featureBuild, R.string.onb_feature_build, R.string.onb_feature_build_body);
    feature(page.featureTerminal, R.string.onb_feature_terminal, R.string.onb_feature_terminal_body);
'''),
            t('''
    feature(
        page.featureCode,
        R.drawable.ic_onb_code,
        R.string.onb_feature_code,
        R.string.onb_feature_code_body);
    feature(
        page.featureBuild,
        R.drawable.ic_onb_build,
        R.string.onb_feature_build,
        R.string.onb_feature_build_body);
    feature(
        page.featureTerminal,
        R.drawable.ic_onb_terminal,
        R.string.onb_feature_terminal,
        R.string.onb_feature_terminal_body);
'''),
        ),
        (
            t('''
  private void feature(OnbFeatureBinding row, int title, int body) {
    row.title.setText(title);
'''),
            t('''
  private void feature(OnbFeatureBinding row, int icon, int title, int body) {
    row.icon.setImageResource(icon);
    row.title.setText(title);
'''),
        ),
        (
            t('''
    final int title;
    final int body;
    final BooleanSupplier granted;
'''),
            t('''
    final int icon;
    final int title;
    final int body;
    final BooleanSupplier granted;
'''),
        ),
        (
            t('''
    Permission(int title, int body, BooleanSupplier granted, Runnable ask) {
      this.title = title;
'''),
            t('''
    Permission(int icon, int title, int body, BooleanSupplier granted, Runnable ask) {
      this.icon = icon;
      this.title = title;
'''),
        ),
        (
            t('''
        new Permission(
            R.string.onb_perm_notifications,
'''),
            t('''
        new Permission(
            R.drawable.ic_onb_bell,
            R.string.onb_perm_notifications,
'''),
        ),
        (
            t('''
        new Permission(
            R.string.onb_perm_install,
'''),
            t('''
        new Permission(
            R.drawable.ic_onb_download,
            R.string.onb_perm_install,
'''),
        ),
        (
            t('''
        new Permission(
            R.string.onb_perm_battery,
'''),
            t('''
        new Permission(
            R.drawable.ic_onb_battery,
            R.string.onb_perm_battery,
'''),
        ),
        (
            t('''
        new Permission(
            R.string.onb_perm_files,
'''),
            t('''
        new Permission(
            R.drawable.ic_onb_folder,
            R.string.onb_perm_files,
'''),
        ),
        (
            t('''
      row.title.setText(permission.title);
      row.body.setText(permission.body);
'''),
            t('''
      row.icon.setImageResource(permission.icon);
      row.title.setText(permission.title);
      row.body.setText(permission.body);
'''),
        ),
        (
            t('''
      Chip chip = new Chip(requireContext());
'''),
            t('''
      Chip chip = (Chip) getLayoutInflater().inflate(R.layout.onb_chip, group, false);
'''),
        ),
        (
            t('''
    progress.bar.setProgressCompat(done * 100 / total, true);
'''),
            t('''
    progress.percent.setText(getString(R.string.onb_percent, done * 100 / total));
    progress.bar.setProgressCompat(done * 100 / total, true);
'''),
        ),
        (
            t('''
    progress.log.setBackgroundResource(R.drawable.bg_onb_card);
'''),
            t('''
    hideLastDivider(progress.steps);
    progress.log.setBackgroundResource(R.drawable.bg_onb_card);
'''),
        ),
        (
            t('''
    OnbRowBinding row = OnbRowBinding.inflate(inflater, progress.steps, false);
    String mark;
    switch (state) {
      case DONE:
        mark = "✓  ";
        break;
      case RUNNING:
        mark = "●  ";
        break;
      case FAILED:
        mark = "✕  ";
        break;
      default:
        mark = "○  ";
        break;
    }
    row.title.setText(mark + title);
    row.body.setText(detail);
    row.body.setVisibility(detail.isEmpty() ? View.GONE : View.VISIBLE);
    row.action.setVisibility(View.GONE);
    progress.steps.addView(row.getRoot());
  }
'''),
            t('''
    OnbStepBinding row = OnbStepBinding.inflate(inflater, progress.steps, false);
    int icon;
    int tint;
    switch (state) {
      case DONE:
        icon = R.drawable.ic_onb_check;
        tint = android.R.attr.colorPrimary;
        break;
      case RUNNING:
        icon = R.drawable.ic_onb_refresh;
        tint = android.R.attr.colorPrimary;
        break;
      case FAILED:
        icon = R.drawable.ic_onb_close;
        tint = com.google.android.material.R.attr.colorError;
        break;
      default:
        icon = R.drawable.ic_onb_circle;
        tint = com.google.android.material.R.attr.colorOutline;
        break;
    }
    row.icon.setImageResource(icon);
    ImageViewCompat.setImageTintList(
        row.icon, ColorStateList.valueOf(MaterialColors.getColor(row.icon, tint)));
    row.title.setText(title);
    row.body.setText(detail);
    row.body.setVisibility(detail.isEmpty() ? View.GONE : View.VISIBLE);
    progress.steps.addView(row.getRoot());
  }

  private static void hideLastDivider(LinearLayout list) {
    int count = list.getChildCount();
    if (count > 0) {
      list.getChildAt(count - 1).findViewById(R.id.divider).setVisibility(View.GONE);
    }
  }
'''),
        ),
        (
            t('''
        TextView line = new TextView(requireContext());
        line.setText("✓  " + step.title());
        line.setPadding(0, 8, 0, 8);
        page.summary.addView(line);
      }
'''),
            t('''
        OnbStepBinding row = OnbStepBinding.inflate(getLayoutInflater(), page.summary, false);
        row.title.setText(step.title());
        row.body.setVisibility(View.GONE);
        ImageViewCompat.setImageTintList(
            row.icon,
            ColorStateList.valueOf(MaterialColors.getColor(row.icon, android.R.attr.colorPrimary)));
        page.summary.addView(row.getRoot());
      }
      hideLastDivider(page.summary);
'''),
        ),
    ],
)


# The icons of the onboarding.
ICONS = {
    "rocket": "M9.19,6.35c-2.04,2.29 -3.44,5.58 -3.57,5.89L2,10.69l4.05,-4.05c0.47,-0.47 1.15,-0.68 1.81,-0.55l1.33,0.26zM11.17,17s3.74,-1.55 5.89,-3.7c5.4,-5.4 4.5,-9.62 4.21,-10.57 -0.95,-0.3 -5.17,-1.19 -10.57,4.21C8.55,9.09 7,12.83 7,12.83L11.17,17zM17.65,14.81c-2.29,2.04 -5.58,3.44 -5.89,3.57L13.31,22l4.05,-4.05c0.47,-0.47 0.68,-1.15 0.55,-1.81l-0.26,-1.33zM9,18c0,0.83 -0.34,1.58 -0.88,2.12C6.94,21.3 2,22 2,22s0.7,-4.94 1.88,-6.12C4.42,15.34 5.17,15 6,15c1.66,0 3,1.34 3,3zM13,9c0,-1.1 0.9,-2 2,-2s2,0.9 2,2 -0.9,2 -2,2 -2,-0.9 -2,-2z",
    "code": "M9.4,16.6L4.8,12l4.6,-4.6L8,6l-6,6 6,6 1.4,-1.4zM14.6,16.6l4.6,-4.6 -4.6,-4.6L16,6l6,6 -6,6 -1.4,-1.4z",
    "build": "M22.7,19l-9.1,-9.1c0.9,-2.3 0.4,-5 -1.5,-6.9 -2,-2 -5,-2.4 -7.4,-1.3L9,6 6,9 1.6,4.7C0.4,7.1 0.9,10.1 2.9,12.1c1.9,1.9 4.6,2.4 6.9,1.5l9.1,9.1c0.4,0.4 1,0.4 1.4,0l2.3,-2.3c0.5,-0.4 0.5,-1.1 0.1,-1.4z",
    "terminal": "M20,4H4c-1.1,0 -2,0.9 -2,2v12c0,1.1 0.9,2 2,2h16c1.1,0 2,-0.9 2,-2V6c0,-1.1 -0.9,-2 -2,-2zM20,18H4V8h16v10zM18,17h-6v-2h6v2zM7.5,17l-1.41,-1.41L8.67,13l-2.59,-2.59L7.5,9l4,4 -4,4z",
    "bell": "M12,22c1.1,0 2,-0.9 2,-2h-4c0,1.1 0.89,2 2,2zM18,16v-5c0,-3.07 -1.64,-5.64 -4.5,-6.32V4c0,-0.83 -0.67,-1.5 -1.5,-1.5s-1.5,0.67 -1.5,1.5v0.68C7.63,5.36 6,7.92 6,11v5l-2,2v1h16v-1l-2,-2z",
    "download": "M19,9h-4V3H9v6H5l7,7 7,-7zM5,18v2h14v-2H5z",
    "battery": "M15.67,4H14V2h-4v2H8.33C7.6,4 7,4.6 7,5.33v15.33C7,21.4 7.6,22 8.33,22h7.33c0.74,0 1.34,-0.6 1.34,-1.33V5.33C17,4.6 16.4,4 15.67,4z",
    "folder": "M10,4H4c-1.1,0 -1.99,0.9 -1.99,2L2,18c0,1.1 0.9,2 2,2h16c1.1,0 2,-0.9 2,-2V8c0,-1.1 -0.9,-2 -2,-2h-8l-2,-2z",
    "check": "M9,16.17L4.83,12l-1.42,1.41L9,19 21,7l-1.41,-1.41z",
    "close": "M19,6.41L17.59,5 12,10.59 6.41,5 5,6.41 10.59,12 5,17.59 6.41,19 12,13.41 17.59,19 19,17.59 13.41,12z",
    "coffee": "M20,3H4v10c0,2.21 1.79,4 4,4h6c2.21,0 4,-1.79 4,-4v-3h2c1.11,0 2,-0.9 2,-2V5c0,-1.11 -0.89,-2 -2,-2zM20,8h-2V5h2v3zM4,19h16v2H4z",
    "phone": "M17,1.01L7,1c-1.1,0 -2,0.9 -2,2v18c0,1.1 0.9,2 2,2h10c1.1,0 2,-0.9 2,-2V3c0,-1.1 -0.9,-1.99 -2,-1.99zM17,19H7V5h10v14z",
    "cpu": "M15,9H9v6h6V9zM13,13h-2v-2h2v2zM21,11V9h-2V7c0,-1.1 -0.9,-2 -2,-2h-2V3h-2v2h-2V3H9v2H7c-1.1,0 -2,0.9 -2,2v2H3v2h2v2H3v2h2v2c0,1.1 0.9,2 2,2h2v2h2v-2h2v2h2v-2h2c1.1,0 2,-0.9 2,-2v-2h2v-2h-2v-2h2zM17,17H7V7h10v10z",
    "search": "M15.5,14h-0.79l-0.28,-0.27C15.41,12.59 16,11.11 16,9.5 16,5.91 13.09,3 9.5,3S3,5.91 3,9.5 5.91,16 9.5,16c1.61,0 3.09,-0.59 4.23,-1.57l0.27,0.28v0.79l5,4.99L20.49,19l-4.99,-5zM9.5,14C7.01,14 5,11.99 5,9.5S7.01,5 9.5,5 14,7.01 14,9.5 11.99,14 9.5,14z",
    "wand": "M7.5,5.6L10,7 8.6,4.5 10,2 7.5,3.4 5,2l1.4,2.5L5,7zM19.5,15.4L17,14l1.4,2.5L17,19l2.5,-1.4L22,19l-1.4,-2.5L22,14zM22,2l-2.5,1.4L17,2l1.4,2.5L17,7l2.5,-1.4L22,7l-1.4,-2.5zM14.37,7.29c-0.39,-0.39 -1.02,-0.39 -1.41,0L1.29,18.96c-0.39,0.39 -0.39,1.02 0,1.41l2.34,2.34c0.39,0.39 1.02,0.39 1.41,0L16.7,11.05c0.39,-0.39 0.39,-1.02 0,-1.41l-2.33,-2.35zM13.34,12.78l-2.12,-2.12 2.44,-2.44 2.12,2.12 -2.44,2.44z",
    "refresh": "M17.65,6.35C16.2,4.9 14.21,4 12,4c-4.42,0 -7.99,3.58 -7.99,8s3.57,8 7.99,8c3.73,0 6.84,-2.55 7.73,-6h-2.08c-0.82,2.33 -3.04,4 -5.65,4 -3.31,0 -6,-2.69 -6,-6s2.69,-6 6,-6c1.66,0 3.14,0.69 4.22,1.78L13,11h7V4l-2.35,2.35z",
    "circle": "M12,2C6.48,2 2,6.48 2,12s4.48,10 10,10 10,-4.48 10,-10S17.52,2 12,2zM12,20c-4.41,0 -8,-3.59 -8,-8s3.59,-8 8,-8 8,3.59 8,8 -3.59,8 -8,8z",
}
ICON = t('''
<?xml version="1.0" encoding="utf-8"?>
<vector xmlns:android="http://schemas.android.com/apk/res/android"
    android:width="24dp"
    android:height="24dp"
    android:tint="?attr/colorOnPrimaryContainer"
    android:viewportWidth="24"
    android:viewportHeight="24">
    <path android:fillColor="#FFFFFFFF" android:pathData="@@PATH@@" />
</vector>
''')
RES = pathlib.Path("feature/onboarding/src/main/res")
for name, path in ICONS.items():
    (RES / "drawable" / ("ic_onb_" + name + ".xml")).write_text(ICON.replace("@@PATH@@", path))

# The toolchain page: one card per choice, built from the same pieces.
HEADER = t('''
                <LinearLayout
                    android:layout_width="match_parent"
                    android:layout_height="wrap_content"
                    android:gravity="center_vertical"
                    android:orientation="horizontal">

                    <ImageView
                        android:layout_width="36dp"
                        android:layout_height="36dp"
                        android:background="@drawable/bg_onb_badge"
                        android:importantForAccessibility="no"
                        android:padding="9dp"
                        android:src="@drawable/ic_onb_@@ICON@@" />

                    <LinearLayout
                        android:layout_width="0dp"
                        android:layout_height="wrap_content"
                        android:layout_marginStart="12dp"
                        android:layout_weight="1"
                        android:orientation="vertical">

                        <TextView
                            android:layout_width="match_parent"
                            android:layout_height="wrap_content"
                            android:text="@string/@@TITLE@@"
                            android:textAppearance="?attr/textAppearanceTitleSmall"
                            android:textColor="?attr/colorOnSurface" />

                        <TextView
                            android:layout_width="match_parent"
                            android:layout_height="wrap_content"
                            android:layout_marginTop="2dp"
                            android:text="@string/@@BODY@@"
                            android:textAppearance="?attr/textAppearanceBodySmall"
                            android:textColor="?attr/colorOnSurfaceVariant" />
                    </LinearLayout>
''')
CARD = t('''
            <LinearLayout
                android:layout_width="match_parent"
                android:layout_height="wrap_content"
                android:layout_marginTop="12dp"
                android:background="@drawable/bg_onb_card"
                android:orientation="vertical"
                android:padding="14dp">

''')
CHIPS = t('''
                </LinearLayout>

                <com.google.android.material.chip.ChipGroup
                    android:id="@+id/@@ID@@"
                    android:layout_width="match_parent"
                    android:layout_height="wrap_content"
                    android:layout_marginTop="10dp"
                    app:selectionRequired="true"
                    app:singleSelection="true" />
            </LinearLayout>

''')
SWITCH = t('''

                    <com.google.android.material.materialswitch.MaterialSwitch
                        android:id="@+id/@@ID@@"
                        android:layout_width="wrap_content"
                        android:layout_height="wrap_content"
                        android:layout_marginStart="12dp"
                        android:contentDescription="@string/@@TITLE@@" />
                </LinearLayout>
            </LinearLayout>

''')
TOP = t('''
<?xml version="1.0" encoding="utf-8"?>
<LinearLayout xmlns:android="http://schemas.android.com/apk/res/android"
    xmlns:app="http://schemas.android.com/apk/res-auto"
    android:layout_width="match_parent"
    android:layout_height="match_parent"
    android:orientation="vertical"
    android:paddingStart="16dp"
    android:paddingTop="8dp"
    android:paddingEnd="16dp"
    android:paddingBottom="16dp">

    <ScrollView
        android:layout_width="match_parent"
        android:layout_height="0dp"
        android:layout_weight="1">

        <LinearLayout
            android:layout_width="match_parent"
            android:layout_height="wrap_content"
            android:orientation="vertical">

            <TextView
                android:layout_width="match_parent"
                android:layout_height="wrap_content"
                android:text="@string/onb_options_title"
                android:textAppearance="?attr/textAppearanceHeadlineSmall"
                android:textColor="?attr/colorOnSurface"
                android:textStyle="bold" />

            <TextView
                android:layout_width="match_parent"
                android:layout_height="wrap_content"
                android:layout_marginTop="8dp"
                android:text="@string/onb_options_body"
                android:textAppearance="?attr/textAppearanceBodyMedium"
                android:textColor="?attr/colorOnSurfaceVariant" />

''')
BOTTOM = t('''
                <TextView
                    android:id="@+id/estimate"
                    android:layout_width="match_parent"
                    android:layout_height="wrap_content"
                    android:textAppearance="?attr/textAppearanceBodyMedium"
                    android:textColor="?attr/colorOnSurface" />

                <com.google.android.material.materialswitch.MaterialSwitch
                    android:id="@+id/wifi_only"
                    android:layout_width="match_parent"
                    android:layout_height="wrap_content"
                    android:layout_marginTop="4dp"
                    android:checked="true"
                    android:text="@string/onb_wifi_only"
                    android:textAppearance="?attr/textAppearanceBodySmall"
                    android:textColor="?attr/colorOnSurfaceVariant" />
            </LinearLayout>
        </LinearLayout>
    </ScrollView>

    <com.google.android.material.button.MaterialButton
        android:id="@+id/install"
        android:layout_width="match_parent"
        android:layout_height="wrap_content"
        android:layout_marginTop="12dp"
        android:minHeight="49dp"
        app:cornerRadius="14dp" />

    <com.google.android.material.button.MaterialButton
        android:id="@+id/later"
        style="@style/Widget.Material3.Button.TextButton"
        android:layout_width="match_parent"
        android:layout_height="wrap_content"
        android:minHeight="49dp"
        android:text="@string/onb_later"
        app:cornerRadius="14dp" />
</LinearLayout>
''')


def header(icon, title, body):
    return HEADER.replace("@@ICON@@", icon).replace("@@TITLE@@", title).replace("@@BODY@@", body)


def chip_card(icon, title, body, group):
    return CARD + header(icon, title, body) + CHIPS.replace("@@ID@@", group)


def switch_card(icon, title, body, switch):
    return (
        CARD
        + header(icon, title, body)
        + SWITCH.replace("@@ID@@", switch).replace("@@TITLE@@", title)
    )


(RES / "layout" / "onb_options.xml").write_text(
    TOP
    + chip_card("coffee", "onb_jdk", "onb_jdk_body", "jdk")
    + chip_card("build", "onb_gradle", "onb_gradle_body", "gradle")
    + chip_card("phone", "onb_sdk", "onb_sdk_body", "sdk")
    + switch_card("cpu", "onb_native", "onb_native_body", "native_tools")
    + switch_card("search", "onb_servers", "onb_servers_body", "servers")
    + switch_card("wand", "onb_formatters", "onb_formatters_body", "formatters")
    + CARD
    + BOTTOM
)
