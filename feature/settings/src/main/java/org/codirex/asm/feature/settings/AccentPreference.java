package org.codirex.asm.feature.settings;

import android.content.Context;
import android.content.res.TypedArray;
import android.graphics.drawable.GradientDrawable;
import android.util.AttributeSet;
import android.view.View;
import android.widget.LinearLayout;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.preference.Preference;
import androidx.preference.PreferenceViewHolder;
import com.google.android.material.color.MaterialColors;

/** The accent colour as a line of round swatches, one of them chosen. The value is an accent name. */
public final class AccentPreference extends Preference {

  private String value;

  public AccentPreference(Context context, AttributeSet attrs) {
    super(context, attrs);
    setLayoutResource(R.layout.preference_accent);
    setSelectable(false);
  }

  @Override
  protected Object onGetDefaultValue(TypedArray a, int index) {
    return a.getString(index);
  }

  @Override
  protected void onSetInitialValue(@Nullable Object defaultValue) {
    value = getPersistedString(defaultValue instanceof String ? (String) defaultValue : Appearance.ACCENT_GREEN);
  }

  @Override
  public void onBindViewHolder(@NonNull PreferenceViewHolder holder) {
    super.onBindViewHolder(holder);
    LinearLayout row = (LinearLayout) holder.findViewById(R.id.swatches);
    row.removeAllViews();
    row.setAlpha(isEnabled() ? 1f : 0.38f);
    CharSequence[] names = getContext().getResources().getTextArray(R.array.appearance_accent_names);
    float density = getContext().getResources().getDisplayMetrics().density;
    int size = Math.round(34 * density);
    int gap = Math.round(12 * density);
    int ring = MaterialColors.getColor(row, com.google.android.material.R.attr.colorOnSurface);
    int outline = MaterialColors.getColor(row, com.google.android.material.R.attr.colorOutlineVariant);
    for (int i = 0; i < Appearance.ACCENTS.length; i++) {
      String accent = Appearance.ACCENTS[i];
      boolean chosen = accent.equals(value);
      GradientDrawable circle = new GradientDrawable();
      circle.setShape(GradientDrawable.OVAL);
      circle.setColor(Appearance.ACCENT_COLORS[i]);
      circle.setStroke(Math.round((chosen ? 3 : 1) * density), chosen ? ring : outline);
      View swatch = new View(getContext());
      LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(size, size);
      params.setMarginEnd(gap);
      swatch.setLayoutParams(params);
      swatch.setBackground(circle);
      swatch.setContentDescription(i < names.length ? names[i] : accent);
      swatch.setEnabled(isEnabled());
      swatch.setOnClickListener(view -> select(accent));
      row.addView(swatch);
    }
  }

  private void select(String accent) {
    if (!accent.equals(value) && callChangeListener(accent)) {
      value = accent;
      persistString(accent);
      notifyChanged();
    }
  }
}
