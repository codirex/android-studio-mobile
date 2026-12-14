import pathlib

R = "feature/git/src/main/res/"
FIELD = (
    "<com.google.android.material.textfield.TextInputLayout\n"
    '            style="@style/Widget.Material3.TextInputLayout.OutlinedBox"\n'
    '            app:boxCornerRadiusBottomEnd="12dp"\n'
    '            app:boxCornerRadiusBottomStart="12dp"\n'
    '            app:boxCornerRadiusTopEnd="12dp"\n'
    '            app:boxCornerRadiusTopStart="12dp"\n'
)
LABEL = (
    '        <TextView\n'
    '            android:layout_width="match_parent"\n'
    '            android:layout_height="wrap_content"\n'
    '            android:layout_marginStart="8dp"\n'
    '            android:layout_marginTop="20dp"\n'
    '            android:layout_marginBottom="4dp"\n'
    '            android:letterSpacing="0.08"\n'
    '            android:text="@string/%s"\n'
    '            android:textAllCaps="true"\n'
    '            android:textAppearance="?attr/textAppearanceLabelSmall"\n'
    '            android:textColor="?attr/colorOnSurfaceVariant" />\n\n'
)


def outlined(s):
    start = "<com.google.android.material.textfield.TextInputLayout\n"
    assert start in s
    return s.replace(start, FIELD)


clone = pathlib.Path(R + "layout/fragment_clone.xml")
s = outlined(clone.read_text())
anchor = '        <com.google.android.material.button.MaterialButtonToggleGroup\n            android:id="@+id/visibility"'
assert s.count(anchor) == 1
s = s.replace(anchor, LABEL % "clone_section_access" + anchor)
anchor = '        <com.google.android.material.textfield.TextInputLayout\n            style="@style/Widget.Material3.TextInputLayout.OutlinedBox"\n            app:boxCornerRadiusBottomEnd="12dp"\n            app:boxCornerRadiusBottomStart="12dp"\n            app:boxCornerRadiusTopEnd="12dp"\n            app:boxCornerRadiusTopStart="12dp"\n            android:id="@+id/folderLayout"'
assert s.count(anchor) == 1, s.count(anchor)
s = s.replace(anchor, LABEL % "clone_section_options" + anchor)
a = s.index('        <com.google.android.material.materialswitch.MaterialSwitch\n            android:id="@+id/shallow"')
end_marker = 'android:text="@string/clone_submodules" />\n'
b = s.index(end_marker) + len(end_marker)
inner = s[a:b].replace('            android:layout_marginTop="8dp"\n', "")
card = (
    "        <LinearLayout\n"
    '            android:layout_width="match_parent"\n'
    '            android:layout_height="wrap_content"\n'
    '            android:layout_marginTop="8dp"\n'
    '            android:background="@drawable/bg_git_card"\n'
    '            android:orientation="vertical"\n'
    '            android:paddingStart="16dp"\n'
    '            android:paddingTop="4dp"\n'
    '            android:paddingEnd="16dp"\n'
    '            android:paddingBottom="4dp">\n\n'
    + inner
    + "        </LinearLayout>\n"
)
s = s[:a] + card + s[b:]
clone.write_text(s)

settings = pathlib.Path(R + "layout/fragment_git_settings.xml")
s = outlined(settings.read_text())
old = (
    'android:textAppearance="?attr/textAppearanceTitleSmall"\n'
    '            android:textColor="?attr/colorPrimary" />'
)
new = (
    'android:letterSpacing="0.08"\n'
    '            android:textAllCaps="true"\n'
    '            android:textAppearance="?attr/textAppearanceLabelSmall"\n'
    '            android:textColor="?attr/colorOnSurfaceVariant" />'
)
assert s.count(old) == 2
s = s.replace(old, new)
settings.write_text(s)

for lang, a_, o_ in (("values", "Access", "Options"), ("values-ar", "الوصول", "الخيارات")):
    pathlib.Path(R + lang + "/strings_git_forms.xml").write_text(
        '<?xml version="1.0" encoding="utf-8"?>\n<resources>\n'
        f'    <string name="clone_section_access">{a_}</string>\n'
        f'    <string name="clone_section_options">{o_}</string>\n'
        "</resources>\n"
    )
