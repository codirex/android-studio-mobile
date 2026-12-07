import os
R = 'feature/settings/src/main/res/'
J = 'feature/settings/src/main/java/org/codirex/asm/feature/settings/'

def sw(key, default, title, summary=None):
    s = f'''        <SwitchPreferenceCompat
            app:defaultValue="{default}"
            app:iconSpaceReserved="false"
            app:key="{key}"
'''
    if summary: s += f'            app:summary="@string/{summary}"\n'
    return s + f'            app:title="@string/{title}" />\n'

def lst(key, default, title, entries, values):
    return f'''        <ListPreference
            app:defaultValue="{default}"
            app:entries="@array/{entries}"
            app:entryValues="@array/{values}"
            app:iconSpaceReserved="false"
            app:key="{key}"
            app:title="@string/{title}"
            app:useSimpleSummaryProvider="true" />
'''

def cat(title, *items):
    return f'    <PreferenceCategory\n        app:iconSpaceReserved="false"\n        app:title="@string/{title}">\n' + ''.join(items) + '    </PreferenceCategory>\n\n'

def screen(*cats):
    return '<?xml version="1.0" encoding="utf-8"?>\n<PreferenceScreen\n    xmlns:android="http://schemas.android.com/apk/res/android"\n    xmlns:app="http://schemas.android.com/apk/res-auto">\n\n' + ''.join(cats).rstrip('\n') + '\n\n</PreferenceScreen>\n'

def seek():
    return '''        <SeekBarPreference
            android:max="28"
            app:defaultValue="16"
            app:iconSpaceReserved="false"
            app:key="editor_text_size"
            app:min="10"
            app:showSeekBarValue="true"
            app:title="@string/settings_editor_text_size" />
'''

open(R+'xml/prefs_editor.xml','w').write(screen(
  cat('settings_editor_text', seek(),
      lst('editor_tab_width','4','settings_editor_tab_width','settings_tab_entries','settings_tab_values'),
      lst('editor_line_spacing','1.0','settings_editor_line_spacing','settings_spacing_entries','settings_spacing_values'),
      sw('editor_ligatures','false','settings_editor_ligatures','settings_editor_ligatures_summary')),
  cat('settings_editor_display',
      sw('editor_word_wrap','false','settings_editor_word_wrap','settings_editor_word_wrap_summary'),
      sw('editor_line_numbers','true','settings_editor_line_numbers'),
      sw('editor_pin_line_numbers','false','settings_editor_pin_numbers','settings_editor_pin_numbers_summary'),
      sw('editor_block_lines','true','settings_editor_block_lines','settings_editor_block_lines_summary'),
      sw('editor_highlight_brackets','true','settings_editor_brackets'),
      sw('editor_sticky_scroll','false','settings_editor_sticky','settings_editor_sticky_summary'),
      sw('editor_pinch_zoom','true','settings_editor_pinch','settings_editor_pinch_summary')),
  cat('settings_editor_behaviour',
      sw('editor_auto_indent','true','settings_editor_auto_indent'),
      sw('editor_auto_pair','true','settings_editor_auto_pair','settings_editor_auto_pair_summary'),
      sw('editor_fast_delete','true','settings_editor_fast_delete','settings_editor_fast_delete_summary'))))

open(R+'xml/prefs_formatters.xml','w').write(screen(
  cat('settings_fmt_general',
      sw('format_on_save','false','settings_fmt_on_save','settings_fmt_on_save_summary'),
      sw('format_final_newline','true','settings_fmt_final_newline'),
      sw('format_trim_trailing','true','settings_fmt_trim')),
  cat('settings_fmt_java',
      lst('format_java_engine','google-java-format','settings_fmt_engine','settings_fmt_java_engine_entries','settings_fmt_java_engine_values'),
      lst('format_java_style','google','settings_fmt_style','settings_fmt_java_style_entries','settings_fmt_java_style_values'),
      sw('format_java_imports','true','settings_fmt_imports','settings_fmt_imports_summary')),
  cat('settings_fmt_kotlin',
      lst('format_kotlin_engine','ktfmt','settings_fmt_engine','settings_fmt_kotlin_engine_entries','settings_fmt_kotlin_engine_values'),
      lst('format_kotlin_style','kotlinlang','settings_fmt_style','settings_fmt_kotlin_style_entries','settings_fmt_kotlin_style_values'),
      sw('format_kotlin_imports','true','settings_fmt_imports','settings_fmt_imports_summary')),
  cat('settings_fmt_xml',
      lst('format_xml_indent','4','settings_fmt_xml_indent','settings_tab_entries','settings_tab_values'),
      lst('format_xml_width','120','settings_fmt_xml_width','settings_width_entries','settings_width_values'),
      lst('format_xml_attributes','wrap','settings_fmt_xml_attributes','settings_attr_entries','settings_attr_values'),
      sw('format_xml_android_order','true','settings_fmt_xml_order','settings_fmt_xml_order_summary'),
      sw('format_xml_space_close','true','settings_fmt_xml_space'),
      sw('format_xml_keep_blank','true','settings_fmt_xml_blank'))))

open(R+'xml/prefs_build.xml','w').write(screen(
  cat('settings_build_sync', sw('build_sync_on_open','true','settings_build_sync_on_open','settings_build_sync_on_open_summary')),
  cat('settings_build_jdk_group', lst('build_jdk','21','settings_build_jdk','settings_jdk_entries','settings_jdk_values')),
  cat('settings_build_gradle',
      sw('build_gradle_daemon','true','settings_build_daemon','settings_build_daemon_summary'),
      sw('build_gradle_parallel','true','settings_build_parallel'),
      sw('build_gradle_offline','false','settings_build_offline','settings_build_offline_summary'),
      lst('build_gradle_heap','1024','settings_build_heap','settings_heap_entries','settings_heap_values')),
  cat('settings_build_tools', '''        <Preference
            app:iconSpaceReserved="false"
            app:key="build_toolchain"
            app:persistent="false"
            app:summary="@string/settings_build_toolchain_summary"
            app:title="@string/settings_build_toolchain" />
        <Preference
            app:iconSpaceReserved="false"
            app:key="build_sdk"
            app:persistent="false"
            app:summary="@string/settings_build_sdk_summary"
            app:title="@string/settings_build_sdk" />
''')))

abis = '''        <MultiSelectListPreference
            app:defaultValue="@array/settings_abi_default"
            app:entries="@array/settings_abi_entries"
            app:entryValues="@array/settings_abi_entries"
            app:iconSpaceReserved="false"
            app:key="native_abis"
            app:summary="@string/settings_native_abis_summary"
            app:title="@string/settings_native_abis" />
'''
open(R+'xml/prefs_native.xml','w').write(screen(
  cat('settings_native_language',
      lst('native_c_std','c17','settings_native_c_std','settings_c_std_entries','settings_c_std_values'),
      lst('native_cpp_std','c++17','settings_native_cpp_std','settings_cpp_std_entries','settings_cpp_std_values')),
  cat('settings_native_tools',
      sw('native_clangd','true','settings_native_clangd','settings_native_clangd_summary'),
      sw('native_clang_tidy','false','settings_native_tidy','settings_native_tidy_summary'),
      sw('native_clang_format','true','settings_native_format','settings_native_format_summary')),
  cat('settings_native_build',
      lst('native_cmake_type','Debug','settings_native_cmake_type','settings_cmake_entries','settings_cmake_values'),
      abis)))

def arr(name, items):
    return f'    <string-array name="{name}" translatable="false">\n' + ''.join(f'        <item>{i}</item>\n' for i in items) + '    </string-array>\n'
arrays = ''.join([
  arr('settings_spacing_entries',['1.0','1.2','1.4','1.6']), arr('settings_spacing_values',['1.0','1.2','1.4','1.6']),
  arr('settings_fmt_java_engine_entries',['Google Java Format','Eclipse JDT']), arr('settings_fmt_java_engine_values',['google-java-format','eclipse']),
  arr('settings_fmt_java_style_entries',['Google (2 spaces)','AOSP (4 spaces)']), arr('settings_fmt_java_style_values',['google','aosp']),
  arr('settings_fmt_kotlin_engine_entries',['ktfmt','ktlint']), arr('settings_fmt_kotlin_engine_values',['ktfmt','ktlint']),
  arr('settings_fmt_kotlin_style_entries',['Kotlin lang (4 spaces)','Google (2 spaces)','Meta (2 spaces)']), arr('settings_fmt_kotlin_style_values',['kotlinlang','google','meta']),
  arr('settings_width_entries',['100','120','140']), arr('settings_width_values',['100','120','140']),
  arr('settings_jdk_entries',['21','17']), arr('settings_jdk_values',['21','17']),
  arr('settings_heap_entries',['512 MB','1 GB','2 GB','3 GB']), arr('settings_heap_values',['512','1024','2048','3072']),
  arr('settings_c_std_entries',['C11','C17','GNU17']), arr('settings_c_std_values',['c11','c17','gnu17']),
  arr('settings_cpp_std_entries',['C++14','C++17','C++20','C++23']), arr('settings_cpp_std_values',['c++14','c++17','c++20','c++23']),
  arr('settings_cmake_entries',['Debug','Release','RelWithDebInfo']), arr('settings_cmake_values',['Debug','Release','RelWithDebInfo']),
  arr('settings_abi_entries',['arm64-v8a','armeabi-v7a','x86_64','x86']), arr('settings_abi_default',['arm64-v8a']),
])
arrays += '''    <string-array name="settings_attr_entries">
        <item>@string/settings_fmt_attr_wrap</item>
        <item>@string/settings_fmt_attr_one</item>
        <item>@string/settings_fmt_attr_keep</item>
    </string-array>
''' + arr('settings_attr_values',['wrap','one_per_line','keep'])
open(R+'values/arrays.xml','w').write('<?xml version="1.0" encoding="utf-8"?>\n<resources>\n'+arrays+'</resources>\n')

S = {
 'settings_formatters':('Formatters','المنسّقات'),
 'settings_formatters_summary':('Java, Kotlin and XML code style','نمط كود Java وKotlin وXML'),
 'settings_native':('C and C++','C وC++'),
 'settings_native_summary':('Standards, clangd, ABIs, CMake','المعايير وclangd والمعماريات وCMake'),
 'settings_editor_line_spacing':('Line spacing','تباعد الأسطر'),
 'settings_editor_ligatures':('Font ligatures','ربط الحروف (Ligatures)'),
 'settings_editor_ligatures_summary':('Joins symbols such as -> and != when the font supports it','يدمج الرموز مثل -> و != إذا كان الخط يدعم ذلك'),
 'settings_editor_pin_numbers':('Pin line numbers','تثبيت أرقام الأسطر'),
 'settings_editor_pin_numbers_summary':('Keep the numbers visible while scrolling sideways','تبقى الأرقام ظاهرة عند التمرير جانبيًا'),
 'settings_editor_block_lines':('Indent guides','خطوط المسافات البادئة'),
 'settings_editor_block_lines_summary':('Draw a line down each block','رسم خط رأسي لكل كتلة'),
 'settings_editor_brackets':('Highlight matching brackets','تمييز الأقواس المتطابقة'),
 'settings_editor_sticky':('Sticky scroll','التمرير الملتصق'),
 'settings_editor_sticky_summary':('Keep the enclosing class and method headers at the top','إبقاء رؤوس الصنف والدالة الحالية في الأعلى'),
 'settings_editor_pinch':('Pinch to zoom','التكبير بالقرص'),
 'settings_editor_pinch_summary':('Change the text size with two fingers','تغيير حجم النص بإصبعين'),
 'settings_editor_behaviour':('Behaviour','السلوك'),
 'settings_editor_auto_indent':('Auto indent','مسافة بادئة تلقائية'),
 'settings_editor_auto_pair':('Close brackets and quotes','إغلاق الأقواس وعلامات الاقتباس'),
 'settings_editor_auto_pair_summary':('Type ( and get ( )','اكتب ( فيظهر ( )'),
 'settings_editor_fast_delete':('Delete empty lines fast','حذف الأسطر الفارغة بسرعة'),
 'settings_editor_fast_delete_summary':('Backspace on an empty line removes its indent at once','مسح سطر فارغ يزيل مسافته دفعة واحدة'),
 'settings_fmt_general':('General','عام'),
 'settings_fmt_on_save':('Format on save','تنسيق عند الحفظ'),
 'settings_fmt_on_save_summary':('Runs the formatter of the file type each time you save','يشغّل منسّق نوع الملف عند كل حفظ'),
 'settings_fmt_final_newline':('End files with a new line','إنهاء الملف بسطر جديد'),
 'settings_fmt_trim':('Trim trailing spaces','حذف المسافات الزائدة في نهاية الأسطر'),
 'settings_fmt_java':('Java','Java'),
 'settings_fmt_kotlin':('Kotlin','Kotlin'),
 'settings_fmt_xml':('XML','XML'),
 'settings_fmt_engine':('Formatter','المنسّق'),
 'settings_fmt_style':('Style','النمط'),
 'settings_fmt_imports':('Organise imports','ترتيب الـ imports'),
 'settings_fmt_imports_summary':('Sort and remove unused imports when formatting','ترتيب وحذف غير المستخدم عند التنسيق'),
 'settings_fmt_xml_indent':('Indent (spaces)','المسافة البادئة (مسافات)'),
 'settings_fmt_xml_width':('Maximum line width','أقصى عرض للسطر'),
 'settings_fmt_xml_attributes':('Attributes','الخصائص (Attributes)'),
 'settings_fmt_attr_wrap':('Wrap when the line is full','التفاف عند امتلاء السطر'),
 'settings_fmt_attr_one':('One per line','واحدة في كل سطر'),
 'settings_fmt_attr_keep':('Keep as written','كما كتبتها'),
 'settings_fmt_xml_order':('Android attribute order','ترتيب خصائص Android'),
 'settings_fmt_xml_order_summary':('Puts id, layout size, then the rest, as Android Studio does','id ثم الأبعاد ثم الباقي، كما يفعل Android Studio'),
 'settings_fmt_xml_space':('Space before />','مسافة قبل />'),
 'settings_fmt_xml_blank':('Keep blank lines','الإبقاء على الأسطر الفارغة'),
 'settings_build_jdk_group':('Java','Java'),
 'settings_build_jdk':('JDK version','إصدار JDK'),
 'settings_build_gradle':('Gradle','Gradle'),
 'settings_build_daemon':('Gradle daemon','Gradle daemon'),
 'settings_build_daemon_summary':('Faster builds after the first one, uses more memory','بناء أسرع بعد الأول، يستهلك ذاكرة أكثر'),
 'settings_build_parallel':('Parallel projects','تنفيذ المشاريع بالتوازي'),
 'settings_build_offline':('Offline mode','وضع عدم الاتصال'),
 'settings_build_offline_summary':('Build only with what is already downloaded','البناء بما تم تنزيله فقط'),
 'settings_build_heap':('Gradle memory','ذاكرة Gradle'),
 'settings_native_language':('Language','اللغة'),
 'settings_native_c_std':('C standard','معيار C'),
 'settings_native_cpp_std':('C++ standard','معيار C++'),
 'settings_native_tools':('Code tools','أدوات الكود'),
 'settings_native_clangd':('Code completion (clangd)','الإكمال التلقائي (clangd)'),
 'settings_native_clangd_summary':('Completion, errors and go to definition for C and C++','إكمال وأخطاء وانتقال للتعريف في C وC++'),
 'settings_native_tidy':('Static analysis (clang-tidy)','التحليل الساكن (clang-tidy)'),
 'settings_native_tidy_summary':('Finds likely bugs while you type; slower on big files','يكتشف الأخطاء المحتملة أثناء الكتابة، أبطأ في الملفات الكبيرة'),
 'settings_native_format':('Format with clang-format','التنسيق بـ clang-format'),
 'settings_native_format_summary':('Uses the project .clang-format file when there is one','يستخدم ملف .clang-format للمشروع إن وُجد'),
 'settings_native_build':('Build','البناء'),
 'settings_native_cmake_type':('CMake build type','نوع بناء CMake'),
 'settings_native_abis':('ABIs','المعماريات (ABIs)'),
 'settings_native_abis_summary':('Architectures a native build produces','المعماريات التي ينتجها بناء native'),
}
for path, idx in ((R+'values/strings.xml',0),(R+'values-ar/strings.xml',1)):
    t = open(path).read()
    add = ''.join(f'    <string name="{k}">{v[idx]}</string>\n' for k,v in S.items() if f'name="{k}"' not in t)
    t = t.replace('</resources>', add+'</resources>')
    open(path,'w').write(t)

h = open(R+'xml/prefs_home.xml').read()
h = h.replace('''        <Preference
            app:iconSpaceReserved="false"
            app:key="home_projects"''','''        <Preference
            app:iconSpaceReserved="false"
            app:key="home_formatters"
            app:summary="@string/settings_formatters_summary"
            app:title="@string/settings_formatters" />
        <Preference
            app:iconSpaceReserved="false"
            app:key="home_native"
            app:summary="@string/settings_native_summary"
            app:title="@string/settings_native" />
        <Preference
            app:iconSpaceReserved="false"
            app:key="home_projects"''')
open(R+'xml/prefs_home.xml','w').write(h)
j = open(J+'SettingsHomeFragment.java').read()
j = j.replace('    onTap("home_projects"','    onTap("home_formatters", () -> open(new FormatterSettingsFragment()));\n    onTap("home_native", () -> open(new NativeSettingsFragment()));\n    onTap("home_projects"')
open(J+'SettingsHomeFragment.java','w').write(j)
for name, xml, title, doc in (('FormatterSettingsFragment','prefs_formatters','settings_formatters','The code style of Java, Kotlin and XML: which formatter runs and how it lays code out.'),
                              ('NativeSettingsFragment','prefs_native','settings_native','C and C++: language standards, clangd, clang-tidy, CMake and the ABIs a native build produces.')):
    open(J+name+'.java','w').write(f'''package org.codirex.asm.feature.settings;

/** {doc} */
public final class {name} extends SettingsPage {{

  @Override
  int preferences() {{
    return R.xml.{xml};
  }}

  @Override
  int title() {{
    return R.string.{title};
  }}
}}
''')
