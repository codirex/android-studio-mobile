package org.codirex.asm.feature.settings;

import android.content.Context;
import android.content.res.ColorStateList;
import android.content.res.TypedArray;
import android.util.AttributeSet;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.preference.Preference;
import androidx.preference.PreferenceViewHolder;
import com.google.android.material.chip.Chip;
import com.google.android.material.chip.ChipGroup;
import com.google.android.material.color.MaterialColors;

/** A setting with a few choices shown as chips, one of them chosen. The value is a string. */
public final class ChoiceChipsPreference extends Preference {

  private CharSequence[] entries = new CharSequence[0];
  private String[] values = new String[0];
  private String value;

  public ChoiceChipsPreference(Context context, AttributeSet attrs) {
    super(context, attrs);
    setLayoutResource(R.layout.preference_chips);
    setSelectable(false);
  }

  /** The labels and the stored values of the chips, in the same order. */
  void setChoices(CharSequence[] entries, String[] values) {
    this.entries = entries;
    this.values = values;
    notifyChanged();
  }

  @Override
  protected Object onGetDefaultValue(TypedArray a, int index) {
    return a.getString(index);
  }

  @Override
  protected void onSetInitialValue(@Nullable Object defaultValue) {
    value = getPersistedString(defaultValue instanceof String ? (String) defaultValue : "");
  }

  @Override
  public void onBindViewHolder(@NonNull PreferenceViewHolder holder) {
    super.onBindViewHolder(holder);
    ChipGroup group = (ChipGroup) holder.findViewById(R.id.chips);
    group.removeAllViews();
    int checkedFill = MaterialColors.getColor(group, com.google.android.material.R.attr.colorPrimaryContainer);
    int fill = MaterialColors.getColor(group, com.google.android.material.R.attr.colorSurfaceContainerHigh);
    int checkedText = MaterialColors.getColor(group, com.google.android.material.R.attr.colorOnPrimaryContainer);
    int text = MaterialColors.getColor(group, com.google.android.material.R.attr.colorOnSurfaceVariant);
    int checkedStroke = MaterialColors.getColor(group, androidx.appcompat.R.attr.colorPrimary);
    int stroke = MaterialColors.getColor(group, com.google.android.material.R.attr.colorOutlineVariant);
    float line = getContext().getResources().getDisplayMetrics().density;
    for (int i = 0; i < entries.length && i < values.length; i++) {
      String choice = values[i];
      Chip chip = new Chip(getContext());
      chip.setText(entries[i]);
      chip.setCheckable(true);
      chip.setCheckedIconVisible(false);
      chip.setChipBackgroundColor(states(checkedFill, fill));
      chip.setTextColor(states(checkedText, text));
      chip.setChipStrokeColor(states(checkedStroke, stroke));
      chip.setChipStrokeWidth(line);
      chip.setChecked(choice.equals(value));
      chip.setOnClickListener(view -> select(choice));
      group.addView(chip);
    }
  }

  private void select(String choice) {
    if (!choice.equals(value) && callChangeListener(choice)) {
      value = choice;
      persistString(choice);
    }
    // Draw the chips again: a tap on the chosen one must not leave it unchecked.
    notifyChanged();
  }

  private static ColorStateList states(int checked, int unchecked) {
    return new ColorStateList(
        new int[][] {new int[] {android.R.attr.state_checked}, new int[] {}},
        new int[] {checked, unchecked});
  }
}
