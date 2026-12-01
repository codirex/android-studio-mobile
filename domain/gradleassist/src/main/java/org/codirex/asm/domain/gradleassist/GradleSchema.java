package org.codirex.asm.domain.gradleassist;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** What the Android Gradle plugin and Gradle itself accept in a build script, by block. */
final class GradleSchema {

  enum Kind {
    BLOCK,
    PROPERTY,
    CALL,
    CONFIGURATION
  }

  /** One thing that can be written in a block. */
  static final class Member {
    final String name;
    final Kind kind;
    final String detail;
    /** The name in a Kotlin script when it differs (isMinifyEnabled), else null. */
    final String ktsName;

    Member(String name, Kind kind, String detail, String ktsName) {
      this.name = name;
      this.kind = kind;
      this.detail = detail;
      this.ktsName = ktsName;
    }
  }

  private static final Map<String, List<Member>> BLOCKS = new HashMap<>();
  static final Map<String, List<String>> VALUES = new HashMap<>();
  static final Map<String, String[]> PLUGINS = new LinkedHashMap<>();
  static final List<String[]> COORDINATES = new ArrayList<>();
  static final List<String> JAVA_VERSIONS =
      Arrays.asList(
          "VERSION_1_8", "VERSION_11", "VERSION_17", "VERSION_21", "VERSION_22", "VERSION_23",
          "VERSION_24", "VERSION_25");

  private GradleSchema() {}

  private static Member b(String name, String detail) {
    return new Member(name, Kind.BLOCK, detail, null);
  }

  private static Member p(String name, String detail) {
    return new Member(name, Kind.PROPERTY, detail, null);
  }

  private static Member p(String name, String detail, String kts) {
    return new Member(name, Kind.PROPERTY, detail, kts);
  }

  private static Member f(String name, String detail) {
    return new Member(name, Kind.CALL, detail, null);
  }

  private static Member c(String name, String detail) {
    return new Member(name, Kind.CONFIGURATION, detail, null);
  }

  private static void block(String name, Member... members) {
    BLOCKS.put(name, Arrays.asList(members));
  }

  /** The members of the innermost block; null if the block is not known. */
  static List<Member> membersOf(List<String> stack) {
    if (stack.isEmpty()) {
      return BLOCKS.get("");
    }
    String last = stack.get(stack.size() - 1);
    String parent = stack.size() > 1 ? stack.get(stack.size() - 2) : "";
    if (parent.equals("buildTypes")) {
      return BLOCKS.get("buildType");
    }
    if (parent.equals("productFlavors")) {
      return BLOCKS.get("productFlavor");
    }
    if (parent.equals("signingConfigs")) {
      return BLOCKS.get("signingConfig");
    }
    return BLOCKS.get(last);
  }

  static {
    block(
        "",
        b("plugins", "Plugins to apply"),
        b("android", "Android Gradle plugin settings"),
        b("dependencies", "Libraries"),
        b("repositories", "Where libraries come from"),
        b("buildscript", "Build script classpath"),
        b("allprojects", "Settings for every project"),
        b("subprojects", "Settings for every sub project"),
        b("configurations", "Dependency configurations"),
        b("tasks", "Tasks"),
        b("ext", "Extra properties"),
        b("java", "Java plugin settings"),
        b("kotlin", "Kotlin plugin settings"),
        b("publishing", "Publishing"),
        b("pluginManagement", "Where plugins come from (settings)"),
        b("dependencyResolutionManagement", "Repositories for all projects (settings)"),
        f("include", "Adds a module (settings)"),
        f("includeBuild", "Adds a composite build"),
        p("rootProject.name", "Name of the build (settings)"),
        f("apply", "Applies a plugin: apply plugin: 'x'"),
        f("task", "Declares a task"));
    block(
        "plugins",
        f("id", "id(\"…\") version \"…\""),
        f("alias", "alias(libs.plugins.…)"),
        f("kotlin", "kotlin(\"…\")"),
        f("`java-library`", "Java library"),
        f("`application`", "Application"),
        f("`maven-publish`", "Publishing"));
    block(
        "android",
        p("namespace", "String: package of R and BuildConfig"),
        p("compileSdk", "Int: API level to compile against"),
        p("buildToolsVersion", "String"),
        p("ndkVersion", "String"),
        p("flavorDimensions", "Dimensions of the flavors"),
        b("defaultConfig", "Settings of every variant"),
        b("buildTypes", "debug, release..."),
        b("productFlavors", "Flavors"),
        b("signingConfigs", "Signing keys"),
        b("compileOptions", "Java language level"),
        b("kotlinOptions", "Kotlin compiler options"),
        b("buildFeatures", "viewBinding, compose, buildConfig..."),
        b("packaging", "What goes into the APK"),
        b("lint", "Lint settings"),
        b("testOptions", "Test settings"),
        b("sourceSets", "Source folders"),
        b("splits", "ABI and density splits"),
        b("composeOptions", "Compose compiler"),
        b("androidResources", "Resource settings"),
        b("externalNativeBuild", "CMake / ndk-build"),
        b("bundle", "App bundle settings"),
        b("dependenciesInfo", "Dependency metadata in the APK"));
    block(
        "defaultConfig",
        p("applicationId", "String: id of the app"),
        p("minSdk", "Int: lowest API level"),
        p("targetSdk", "Int: API level it is tested on"),
        p("versionCode", "Int: grows with every release"),
        p("versionName", "String: shown to users"),
        p("testInstrumentationRunner", "String"),
        p("multiDexEnabled", "Boolean"),
        p("signingConfig", "Signing config"),
        f("proguardFiles", "proguardFiles(getDefaultProguardFile(...), ...)"),
        f("consumerProguardFiles", "Rules for users of a library"),
        f("buildConfigField", "buildConfigField(\"type\", \"NAME\", \"value\")"),
        f("resValue", "resValue(\"type\", \"name\", \"value\")"),
        f("missingDimensionStrategy", "Which flavor to take of a library"),
        p("manifestPlaceholders", "Map for ${placeholders} in the manifest"),
        p("resourceConfigurations", "Languages and densities to keep"),
        b("vectorDrawables", "useSupportLibrary"),
        b("ndk", "abiFilters"),
        b("externalNativeBuild", "CMake / ndk-build arguments"));
    block(
        "buildType",
        p("minifyEnabled", "Boolean: shrink code with R8", "isMinifyEnabled"),
        p("shrinkResources", "Boolean", "isShrinkResources"),
        p("debuggable", "Boolean", "isDebuggable"),
        p("jniDebuggable", "Boolean", "isJniDebuggable"),
        p("crunchPngs", "Boolean", "isCrunchPngs"),
        p("testCoverageEnabled", "Boolean", "enableAndroidTestCoverage"),
        p("signingConfig", "Signing config"),
        p("applicationIdSuffix", "String"),
        p("versionNameSuffix", "String"),
        p("matchingFallbacks", "Build types to use of libraries"),
        f("proguardFiles", "proguardFiles(getDefaultProguardFile(...), ...)"),
        f("buildConfigField", "buildConfigField(\"type\", \"NAME\", \"value\")"),
        f("resValue", "resValue(\"type\", \"name\", \"value\")"),
        f("initWith", "Copies another build type"),
        p("manifestPlaceholders", "Map for ${placeholders} in the manifest"),
        b("ndk", "abiFilters"));
    block(
        "productFlavor",
        p("dimension", "String"),
        p("applicationId", "String"),
        p("applicationIdSuffix", "String"),
        p("versionName", "String"),
        p("versionNameSuffix", "String"),
        p("minSdk", "Int"),
        p("targetSdk", "Int"),
        f("buildConfigField", "buildConfigField(\"type\", \"NAME\", \"value\")"),
        f("resValue", "resValue(\"type\", \"name\", \"value\")"),
        p("manifestPlaceholders", "Map"));
    block(
        "signingConfig",
        p("storeFile", "file(\"…\")"),
        p("storePassword", "String"),
        p("keyAlias", "String"),
        p("keyPassword", "String"),
        p("storeType", "String"));
    block(
        "compileOptions",
        p("sourceCompatibility", "JavaVersion"),
        p("targetCompatibility", "JavaVersion"),
        p("coreLibraryDesugaringEnabled", "Boolean", "isCoreLibraryDesugaringEnabled"),
        p("encoding", "String"));
    block(
        "kotlinOptions",
        p("jvmTarget", "String: \"17\""),
        p("freeCompilerArgs", "List of arguments"),
        p("allWarningsAsErrors", "Boolean"));
    block(
        "buildFeatures",
        p("viewBinding", "Boolean"),
        p("dataBinding", "Boolean"),
        p("compose", "Boolean"),
        p("buildConfig", "Boolean: generate BuildConfig"),
        p("aidl", "Boolean"),
        p("renderScript", "Boolean"),
        p("shaders", "Boolean"),
        p("resValues", "Boolean"),
        p("prefab", "Boolean"));
    block(
        "packaging",
        b("resources", "excludes / pickFirsts"),
        b("jniLibs", "useLegacyPackaging, pickFirsts"),
        b("dex", "useLegacyPackaging"));
    block(
        "lint",
        p("abortOnError", "Boolean"),
        p("checkReleaseBuilds", "Boolean"),
        p("warningsAsErrors", "Boolean"),
        p("baseline", "file(\"lint-baseline.xml\")"),
        p("lintConfig", "File"),
        p("disable", "Set of issue ids"),
        p("enable", "Set of issue ids"));
    block(
        "testOptions",
        b("unitTests", "includeAndroidResources, returnDefaultValues"),
        p("animationsDisabled", "Boolean"));
    block("composeOptions", p("kotlinCompilerExtensionVersion", "String"));
    block("splits", b("abi", "enable, include, universalApk"), b("density", "enable"));
    block(
        "androidResources",
        p("noCompress", "File extensions kept uncompressed"),
        p("localeFilters", "Languages to keep"));
    block(
        "dependencies",
        c("implementation", "On the compile and runtime classpath"),
        c("api", "Part of the API of a library"),
        c("compileOnly", "Only to compile"),
        c("runtimeOnly", "Only at run time"),
        c("debugImplementation", "Debug variant only"),
        c("releaseImplementation", "Release variant only"),
        c("testImplementation", "Unit tests"),
        c("testCompileOnly", "Unit tests, compile only"),
        c("testRuntimeOnly", "Unit tests, run time only"),
        c("androidTestImplementation", "Instrumented tests"),
        c("annotationProcessor", "Java annotation processor"),
        c("kapt", "Kotlin annotation processor"),
        c("ksp", "Kotlin symbol processor"),
        c("coreLibraryDesugaring", "Java 8+ APIs on old devices"),
        c("lintChecks", "Custom lint rules"),
        c("classpath", "Build script dependency"),
        c("constraints", "Version constraints"));
    block(
        "repositories",
        f("google", "Google Maven"),
        f("mavenCentral", "Maven Central"),
        f("gradlePluginPortal", "Gradle plugin portal"),
        f("mavenLocal", "~/.m2"),
        b("maven", "A Maven repository: url = uri(\"…\")"),
        b("flatDir", "Folder of jars"),
        b("ivy", "Ivy repository"));
    block(
        "buildscript",
        b("repositories", "Where the plugins come from"),
        b("dependencies", "Plugins as classpath entries"),
        b("ext", "Extra properties"));
    block(
        "allprojects",
        b("repositories", "Repositories"),
        b("dependencies", "Dependencies"),
        b("plugins", "Plugins"),
        b("tasks", "Tasks"),
        b("ext", "Extra properties"),
        f("afterEvaluate", "After the project is configured"),
        f("apply", "Applies a plugin"));
    block(
        "subprojects",
        b("repositories", "Repositories"),
        b("dependencies", "Dependencies"),
        b("plugins", "Plugins"),
        b("tasks", "Tasks"),
        b("ext", "Extra properties"),
        f("afterEvaluate", "After the project is configured"),
        f("apply", "Applies a plugin"));
    block(
        "pluginManagement",
        b("repositories", "Plugin repositories"),
        b("plugins", "Plugin versions"),
        b("resolutionStrategy", "Rules"),
        f("includeBuild", "Composite build"));
    block(
        "dependencyResolutionManagement",
        b("repositories", "Repositories for all projects"),
        p("repositoriesMode", "RepositoriesMode"),
        b("versionCatalogs", "Catalogs"));
    block(
        "java",
        p("sourceCompatibility", "JavaVersion"),
        p("targetCompatibility", "JavaVersion"),
        b("toolchain", "languageVersion = JavaLanguageVersion.of(17)"),
        f("withSourcesJar", "Also build a sources jar"),
        f("withJavadocJar", "Also build a javadoc jar"));
    block(
        "kotlin",
        f("jvmToolchain", "jvmToolchain(17)"),
        b("compilerOptions", "Compiler options"));
    block(
        "tasks",
        f("register", "register(\"name\") { }"),
        f("named", "named(\"name\") { }"),
        f("withType", "withType(Test) { }"),
        f("create", "create(\"name\") { }"));
    block("publishing", b("publications", "What is published"), b("repositories", "Where to"));
    block("maven", p("url", "uri(\"…\")"), b("content", "Which groups come from here"), b("credentials", "username, password"));

    values("minifyEnabled", "true", "false");
    values("isMinifyEnabled", "true", "false");
    for (String flag :
        new String[] {
          "shrinkResources", "debuggable", "jniDebuggable", "crunchPngs", "multiDexEnabled",
          "viewBinding", "dataBinding", "compose", "buildConfig", "aidl", "renderScript", "shaders",
          "resValues", "prefab", "abortOnError", "checkReleaseBuilds", "warningsAsErrors",
          "animationsDisabled", "allWarningsAsErrors", "coreLibraryDesugaringEnabled",
          "testCoverageEnabled"
        }) {
      values(flag, "true", "false");
    }
    values("compileSdk", "37", "36", "35", "34", "33");
    values("targetSdk", "37", "36", "35", "34", "33", "28");
    values("minSdk", "24", "26", "28", "29", "30", "21");
    values("jvmTarget", "\"17\"", "\"21\"", "\"11\"", "\"1.8\"");
    values("testInstrumentationRunner", "\"androidx.test.runner.AndroidJUnitRunner\"");
    values("signingConfig", "signingConfigs.debug", "signingConfigs.release");
    values(
        "repositoriesMode",
        "RepositoriesMode.FAIL_ON_PROJECT_REPOS",
        "RepositoriesMode.PREFER_SETTINGS",
        "RepositoriesMode.PREFER_PROJECT");
    values("storeType", "\"pkcs12\"", "\"jks\"");

    plugin("com.android.application", "Android app");
    plugin("com.android.library", "Android library");
    plugin("com.android.test", "Android test module");
    plugin("com.android.dynamic-feature", "Dynamic feature");
    plugin("org.jetbrains.kotlin.android", "Kotlin for Android");
    plugin("org.jetbrains.kotlin.jvm", "Kotlin for the JVM");
    plugin("org.jetbrains.kotlin.kapt", "Kotlin annotation processing");
    plugin("org.jetbrains.kotlin.plugin.compose", "Compose compiler");
    plugin("org.jetbrains.kotlin.plugin.serialization", "kotlinx.serialization");
    plugin("org.jetbrains.kotlin.plugin.parcelize", "Parcelize");
    plugin("com.google.devtools.ksp", "Kotlin symbol processing");
    plugin("com.google.dagger.hilt.android", "Hilt");
    plugin("com.google.gms.google-services", "Firebase / Google services");
    plugin("com.google.firebase.crashlytics", "Crashlytics");
    plugin("androidx.navigation.safeargs", "Safe Args (Java)");
    plugin("androidx.navigation.safeargs.kotlin", "Safe Args (Kotlin)");
    plugin("org.codirex.trace", "codirex trace");
    plugin("java-library", "Java library");
    plugin("application", "Java application");
    plugin("maven-publish", "Publishing");
    plugin("signing", "Signing");

    coordinate("androidx.core:core-ktx:1.16.0");
    coordinate("androidx.core:core:1.16.0");
    coordinate("androidx.appcompat:appcompat:1.7.1");
    coordinate("androidx.activity:activity:1.10.1");
    coordinate("androidx.activity:activity-ktx:1.10.1");
    coordinate("androidx.fragment:fragment:1.8.8");
    coordinate("androidx.fragment:fragment-ktx:1.8.8");
    coordinate("androidx.constraintlayout:constraintlayout:2.2.1");
    coordinate("androidx.recyclerview:recyclerview:1.4.0");
    coordinate("androidx.cardview:cardview:1.0.0");
    coordinate("androidx.viewpager2:viewpager2:1.1.0");
    coordinate("androidx.swiperefreshlayout:swiperefreshlayout:1.1.0");
    coordinate("androidx.preference:preference:1.2.1");
    coordinate("androidx.lifecycle:lifecycle-viewmodel:2.9.1");
    coordinate("androidx.lifecycle:lifecycle-viewmodel-ktx:2.9.1");
    coordinate("androidx.lifecycle:lifecycle-livedata:2.9.1");
    coordinate("androidx.lifecycle:lifecycle-runtime-ktx:2.9.1");
    coordinate("androidx.navigation:navigation-fragment:2.9.1");
    coordinate("androidx.navigation:navigation-ui:2.9.1");
    coordinate("androidx.navigation:navigation-fragment-ktx:2.9.1");
    coordinate("androidx.room:room-runtime:2.7.2");
    coordinate("androidx.room:room-compiler:2.7.2");
    coordinate("androidx.room:room-ktx:2.7.2");
    coordinate("androidx.work:work-runtime:2.10.2");
    coordinate("androidx.work:work-runtime-ktx:2.10.2");
    coordinate("androidx.datastore:datastore-preferences:1.1.7");
    coordinate("androidx.startup:startup-runtime:1.2.0");
    coordinate("androidx.annotation:annotation:1.9.1");
    coordinate("androidx.documentfile:documentfile:1.1.0");
    coordinate("androidx.webkit:webkit:1.14.0");
    coordinate("androidx.compose.ui:ui:1.8.3");
    coordinate("androidx.compose.material3:material3:1.3.2");
    coordinate("androidx.compose.foundation:foundation:1.8.3");
    coordinate("androidx.activity:activity-compose:1.10.1");
    coordinate("com.google.android.material:material:1.12.0");
    coordinate("com.google.dagger:hilt-android:2.57");
    coordinate("com.google.dagger:hilt-android-compiler:2.57");
    coordinate("com.google.dagger:dagger:2.57");
    coordinate("com.google.dagger:dagger-compiler:2.57");
    coordinate("com.google.code.gson:gson:2.13.1");
    coordinate("com.google.guava:guava:33.4.8-android");
    coordinate("com.squareup.okhttp3:okhttp:4.12.0");
    coordinate("com.squareup.okhttp3:logging-interceptor:4.12.0");
    coordinate("com.squareup.retrofit2:retrofit:3.0.0");
    coordinate("com.squareup.retrofit2:converter-gson:3.0.0");
    coordinate("com.squareup.moshi:moshi:1.15.2");
    coordinate("com.github.bumptech.glide:glide:4.16.0");
    coordinate("com.github.bumptech.glide:compiler:4.16.0");
    coordinate("io.coil-kt:coil:2.7.0");
    coordinate("io.reactivex.rxjava3:rxjava:3.1.11");
    coordinate("io.reactivex.rxjava3:rxandroid:3.0.2");
    coordinate("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.10.2");
    coordinate("org.jetbrains.kotlinx:kotlinx-coroutines-core:1.10.2");
    coordinate("org.jetbrains.kotlinx:kotlinx-serialization-json:1.9.0");
    coordinate("org.jetbrains.kotlin:kotlin-stdlib:2.2.0");
    coordinate("org.slf4j:slf4j-api:2.0.17");
    coordinate("org.apache.commons:commons-lang3:3.18.0");
    coordinate("com.jakewharton.timber:timber:5.0.1");
    coordinate("junit:junit:4.13.2");
    coordinate("org.junit.jupiter:junit-jupiter:5.13.3");
    coordinate("org.mockito:mockito-core:5.18.0");
    coordinate("org.robolectric:robolectric:4.15.1");
    coordinate("com.google.truth:truth:1.4.4");
    coordinate("androidx.test.ext:junit:1.2.1");
    coordinate("androidx.test.espresso:espresso-core:3.6.1");
    coordinate("androidx.test:runner:1.6.2");
    coordinate("com.android.tools:desugar_jdk_libs:2.1.5");
    coordinate("io.github.Rosemoe.sora-editor:editor:0.24.7");
    coordinate("io.github.Rosemoe.sora-editor:language-textmate:0.24.7");
  }

  private static void values(String name, String... values) {
    VALUES.put(name, Arrays.asList(values));
  }

  private static void plugin(String id, String detail) {
    PLUGINS.put(id, new String[] {detail});
  }

  private static void coordinate(String full) {
    COORDINATES.add(full.split(":"));
  }
}
