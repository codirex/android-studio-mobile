package org.codirex.asm.feature.plugins;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.util.TypedValue;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import com.google.android.material.color.MaterialColors;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.materialswitch.MaterialSwitch;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;
import java.util.List;
import org.codirex.asm.domain.plugin.PluginSetting;

/**
 * The settings page of one plugin (ADR-0049). It is drawn from the lines the plugin declares in
 * plugin.json and writes each change straight to the plugin's preferences, which the plugin reads.
 */
public final class PluginSettingsFragment extends Fragment {

  private static final String ARG_ID = "id";

  public static PluginSettingsFragment of(String pluginId) {
    PluginSettingsFragment fragment = new PluginSettingsFragment();
    Bundle args = new Bundle();
    args.putString(ARG_ID, pluginId);
    fragment.setArguments(args);
    return fragment;
  }

  @Nullable
  @Override
  public View onCreateView(
      @NonNull LayoutInflater inflater,
      @Nullable ViewGroup container,
      @Nullable Bundle savedInstanceState) {
    Context context = requireContext();
    String id = requireArguments().getString(ARG_ID, "");
    PluginsHost host = ((PluginsFragment.Host) requireActivity()).pluginsHost();
    List<PluginSetting> settings = host.settings(id);
    SharedPreferences prefs = host.preferences(id);

    for (PluginInfo info : host.plugins()) {
      if (info.id.equals(id)) {
        requireActivity().setTitle(info.name);
      }
    }

    LinearLayout list = new LinearLayout(context);
    list.setOrientation(LinearLayout.VERTICAL);
    int pad = dp(16);
    list.setPadding(pad, dp(8), pad, pad);
    for (PluginSetting setting : settings) {
      switch (setting.type()) {
        case BOOLEAN:
          list.addView(switchRow(context, prefs, setting));
          break;
        case STRING:
          list.addView(textRow(context, prefs, setting));
          break;
        default:
          list.addView(choiceRow(context, prefs, setting));
          break;
      }
    }
    ScrollView scroll = new ScrollView(context);
    scroll.setFillViewport(true);
    scroll.addView(list);
    return scroll;
  }

  private View switchRow(Context context, SharedPreferences prefs, PluginSetting setting) {
    LinearLayout row = column(context);
    MaterialSwitch toggle = new MaterialSwitch(context);
    toggle.setText(setting.title());
    toggle.setChecked(prefs.getBoolean(setting.key(), setting.defaultBoolean()));
    toggle.setOnCheckedChangeListener(
        (button, checked) -> prefs.edit().putBoolean(setting.key(), checked).apply());
    row.addView(toggle);
    addSummary(context, row, setting.summary());
    return row;
  }

  private View textRow(Context context, SharedPreferences prefs, PluginSetting setting) {
    LinearLayout row = column(context);
    TextInputLayout layout = new TextInputLayout(context);
    layout.setHint(setting.title());
    if (!setting.summary().isEmpty()) {
      layout.setHelperText(setting.summary());
    }
    TextInputEditText field = new TextInputEditText(layout.getContext());
    field.setSingleLine(true);
    field.setText(prefs.getString(setting.key(), setting.defaultValue()));
    field.addTextChangedListener(
        new TextWatcher() {
          @Override
          public void beforeTextChanged(CharSequence s, int start, int count, int after) {}

          @Override
          public void onTextChanged(CharSequence s, int start, int before, int count) {}

          @Override
          public void afterTextChanged(Editable s) {
            prefs.edit().putString(setting.key(), s.toString()).apply();
          }
        });
    layout.addView(field);
    row.addView(layout);
    return row;
  }

  private View choiceRow(Context context, SharedPreferences prefs, PluginSetting setting) {
    LinearLayout row = column(context);
    row.setClickable(true);
    row.setFocusable(true);
    TypedValue ripple = new TypedValue();
    if (context.getTheme().resolveAttribute(android.R.attr.selectableItemBackground, ripple, true)) {
      row.setBackgroundResource(ripple.resourceId);
    }
    TextView title = new TextView(context);
    title.setText(setting.title());
    title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16);
    title.setTextColor(MaterialColors.getColor(row, android.R.attr.textColorPrimary));
    row.addView(title);
    TextView value = new TextView(context);
    value.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
    value.setTextColor(MaterialColors.getColor(row, com.google.android.material.R.attr.colorOnSurfaceVariant));
    value.setText(currentChoice(prefs, setting));
    row.addView(value);
    addSummary(context, row, setting.summary());
    row.setOnClickListener(
        v -> {
          final List<String> choices = setting.choices();
          int checked = Math.max(0, choices.indexOf(currentChoice(prefs, setting)));
          new MaterialAlertDialogBuilder(context)
              .setTitle(setting.title())
              .setSingleChoiceItems(
                  choices.toArray(new String[0]),
                  checked,
                  (dialog, which) -> {
                    prefs.edit().putString(setting.key(), choices.get(which)).apply();
                    value.setText(choices.get(which));
                    dialog.dismiss();
                  })
              .setNegativeButton(android.R.string.cancel, null)
              .show();
        });
    return row;
  }

  /** The stored choice, or the default when the plugin stored something that is not offered. */
  private static String currentChoice(SharedPreferences prefs, PluginSetting setting) {
    String stored = prefs.getString(setting.key(), setting.defaultValue());
    return setting.choices().contains(stored) ? stored : setting.defaultValue();
  }

  private LinearLayout column(Context context) {
    LinearLayout row = new LinearLayout(context);
    row.setOrientation(LinearLayout.VERTICAL);
    row.setPadding(0, dp(10), 0, dp(10));
    return row;
  }

  private void addSummary(Context context, LinearLayout row, String summary) {
    if (summary.isEmpty()) {
      return;
    }
    TextView text = new TextView(context);
    text.setText(summary);
    text.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
    text.setTextColor(MaterialColors.getColor(row, com.google.android.material.R.attr.colorOnSurfaceVariant));
    row.addView(text);
  }

  private int dp(int value) {
    return Math.round(value * getResources().getDisplayMetrics().density);
  }
}
