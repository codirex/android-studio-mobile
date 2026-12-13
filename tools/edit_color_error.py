import pathlib

p = pathlib.Path("feature/onboarding/src/main/java/org/codirex/asm/feature/onboarding/OnboardingFragment.java")
s = p.read_text()
old = "com.google.android.material.R.attr.colorError"
new = "androidx.appcompat.R.attr.colorError"
assert s.count(old) == 1
p.write_text(s.replace(old, new))
