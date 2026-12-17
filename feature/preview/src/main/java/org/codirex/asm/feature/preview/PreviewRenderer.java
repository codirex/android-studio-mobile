package org.codirex.asm.feature.preview;

import android.content.Context;
import android.content.ContextWrapper;
import android.content.res.AssetManager;
import android.content.res.Configuration;
import android.content.res.Resources;
import android.content.res.XmlResourceParser;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.os.Build;
import android.os.Bundle;
import android.util.AttributeSet;
import android.util.DisplayMetrics;
import android.util.TypedValue;
import android.view.ContextThemeWrapper;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.TextView;
import dalvik.system.DexClassLoader;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.lang.reflect.Constructor;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import org.xmlpull.v1.XmlPullParser;

/**
 * The real preview (ADR-0040): the layout is inflated by the platform's own LayoutInflater, with
 * the resources, the classes and the theme of the built project, so its views are the project's
 * views and look as they will on a device. Runs on the main thread of the preview process.
 */
final class PreviewRenderer {

  private static final String ANDROID_NS = "http://schemas.android.com/apk/res/android";
  private static final String[] FRAMEWORK_PREFIXES = {
    "android.widget.", "android.view.", "android.webkit."
  };

  private static String loadedApk;
  private static long loadedModified;
  private static ClassLoader loadedLoader;

  private PreviewRenderer() {}

  static Bundle render(Context app, Bundle request) {
    Bundle out = new Bundle();
    try {
      if (PreviewProtocol.MODE_DRAWABLES.equals(request.getString(PreviewProtocol.MODE))) {
        DrawableRenderer.draw(app, request, out);
      } else {
        draw(app, request, out);
      }
      out.putBoolean(PreviewProtocol.OK, true);
    } catch (Throwable t) {
      out.putBoolean(PreviewProtocol.OK, false);
      out.putString(PreviewProtocol.ERROR, describe(t));
    }
    return out;
  }

  static String describe(Throwable t) {
    Throwable root = t;
    while (root.getCause() != null && root.getCause() != root) {
      root = root.getCause();
    }
    String message = t.getClass().getSimpleName() + ": " + t.getMessage();
    if (root != t) {
      message += " (" + root.getClass().getSimpleName() + ": " + root.getMessage() + ")";
    }
    return message;
  }

  private static synchronized ClassLoader loaderFor(Context app, String apk) {
    long modified = new File(apk).lastModified();
    if (loadedLoader != null && apk.equals(loadedApk) && modified == loadedModified) {
      return loadedLoader;
    }
    File optimized = new File(app.getCodeCacheDir(), "preview-dex");
    optimized.mkdirs();
    // The parent is the boot class loader: the classes of the IDE must not leak into the project.
    loadedLoader = new DexClassLoader(apk, optimized.getPath(), null, Context.class.getClassLoader());
    loadedApk = apk;
    loadedModified = modified;
    return loadedLoader;
  }

  private static AssetManager newAssetManager() throws ReflectiveOperationException {
    return AssetManager.class.getDeclaredConstructor().newInstance();
  }

  /** {@code addAssetPath} is hidden in the newest SDKs; it is still there at run time. */
  private static int addAssetPath(AssetManager assets, String path) throws ReflectiveOperationException {
    return (Integer) AssetManager.class.getMethod("addAssetPath", String.class).invoke(assets, path);
  }

  /** A context whose theme is only the project's, never a copy of the IDE's. */
  private static final class PreviewContext extends ContextThemeWrapper {
    private final Resources resources;
    private final ClassLoader loader;

    PreviewContext(Context app, Resources resources, ClassLoader loader, int theme) {
      super(
          new ContextWrapper(app) {
            @Override
            public Resources.Theme getTheme() {
              return null;
            }
          },
          theme);
      this.resources = resources;
      this.loader = loader;
    }

    @Override
    public Resources getResources() {
      return resources;
    }

    @Override
    public AssetManager getAssets() {
      return resources.getAssets();
    }

    @Override
    public ClassLoader getClassLoader() {
      return loader;
    }
  }

  /** The loaded project: its resources, classes and theme, shared by layouts and drawables. */
  static final class Env {
    AssetManager assets;
    Resources resources;
    int overlayCookie;
    String appPackage;
    ClassLoader loader;
    Context context;
  }

  /** Opens the built app (and the overlay when there is one) the way the project sees itself. */
  static Env open(Context app, Bundle request, Bundle out) throws Exception {
    String baseApk = request.getString(PreviewProtocol.BASE_APK);
    String overlayApk = request.getString(PreviewProtocol.OVERLAY_APK);
    String themeName = request.getString(PreviewProtocol.THEME);
    int width = request.getInt(PreviewProtocol.WIDTH_PX);
    int height = request.getInt(PreviewProtocol.HEIGHT_PX);
    int dpi = request.getInt(PreviewProtocol.DPI, 420);
    boolean night = request.getBoolean(PreviewProtocol.NIGHT);
    boolean rtl = request.getBoolean(PreviewProtocol.RTL);
    if (baseApk == null || width <= 0 || height <= 0) {
      throw new IllegalArgumentException("incomplete request");
    }

    DisplayMetrics metrics = new DisplayMetrics();
    metrics.setTo(app.getResources().getDisplayMetrics());
    metrics.densityDpi = dpi;
    metrics.density = dpi / 160f;
    metrics.scaledDensity = metrics.density;
    metrics.xdpi = dpi;
    metrics.ydpi = dpi;
    metrics.widthPixels = width;
    metrics.heightPixels = height;
    Configuration configuration = new Configuration(app.getResources().getConfiguration());
    configuration.densityDpi = dpi;
    configuration.screenWidthDp = (int) (width / metrics.density);
    configuration.screenHeightDp = (int) (height / metrics.density);
    configuration.smallestScreenWidthDp = Math.min(configuration.screenWidthDp, configuration.screenHeightDp);
    configuration.orientation =
        width > height ? Configuration.ORIENTATION_LANDSCAPE : Configuration.ORIENTATION_PORTRAIT;
    configuration.uiMode =
        (configuration.uiMode & ~Configuration.UI_MODE_NIGHT_MASK)
            | (night ? Configuration.UI_MODE_NIGHT_YES : Configuration.UI_MODE_NIGHT_NO);
    if (rtl) {
      configuration.setLocale(new java.util.Locale("ar"));
      configuration.setLayoutDirection(new java.util.Locale("ar"));
    }

    AssetManager assets = newAssetManager();
    int baseCookie = addAssetPath(assets, baseApk);
    int overlayCookie = overlayApk == null ? 0 : addAssetPath(assets, overlayApk);
    if (baseCookie == 0 || (overlayApk != null && overlayCookie == 0)) {
      throw new IOException("the built app or the overlay cannot be opened");
    }
    Resources resources = new Resources(assets, metrics, configuration);

    String appPackage = null;
    int manifestTheme = 0;
    try (XmlResourceParser manifest = assets.openXmlResourceParser(baseCookie, "AndroidManifest.xml")) {
      int event;
      while ((event = manifest.next()) != XmlPullParser.END_DOCUMENT) {
        if (event != XmlPullParser.START_TAG) {
          continue;
        }
        if (manifest.getName().equals("manifest")) {
          appPackage = manifest.getAttributeValue(null, "package");
        } else if (manifest.getName().equals("application")) {
          manifestTheme = manifest.getAttributeResourceValue(ANDROID_NS, "theme", 0);
          break;
        }
      }
    }
    int themeId = 0;
    if (themeName != null && !themeName.isEmpty() && appPackage != null) {
      themeId = resources.getIdentifier(themeName, "style", appPackage);
    }
    if (themeId == 0) {
      themeId = manifestTheme;
    }
    if (themeId == 0) {
      themeId = android.R.style.Theme_DeviceDefault_Light;
    }
    try {
      out.putString(PreviewProtocol.THEME_NAME, resources.getResourceEntryName(themeId));
    } catch (Resources.NotFoundException e) {
      out.putString(PreviewProtocol.THEME_NAME, "");
    }

    ClassLoader loader = loaderFor(app, baseApk);
    Env env = new Env();
    env.assets = assets;
    env.resources = resources;
    env.overlayCookie = overlayCookie;
    env.appPackage = appPackage;
    env.loader = loader;
    env.context = new PreviewContext(app, resources, loader, themeId);
    return env;
  }

  private static void draw(Context app, Bundle request, Bundle out) throws Exception {
    String layoutFile = request.getString(PreviewProtocol.LAYOUT_FILE);
    String outPng = request.getString(PreviewProtocol.OUT_PNG);
    int width = request.getInt(PreviewProtocol.WIDTH_PX);
    int height = request.getInt(PreviewProtocol.HEIGHT_PX);
    if (request.getString(PreviewProtocol.OVERLAY_APK) == null || layoutFile == null || outPng == null) {
      throw new IllegalArgumentException("incomplete request");
    }
    Env env = open(app, request, out);
    AssetManager assets = env.assets;
    Resources resources = env.resources;
    int overlayCookie = env.overlayCookie;
    String appPackage = env.appPackage;
    ClassLoader loader = env.loader;
    Context context = env.context;
    FrameLayout root = new FrameLayout(context);
    root.setLayoutDirection(
        request.getBoolean(PreviewProtocol.RTL) ? View.LAYOUT_DIRECTION_RTL : View.LAYOUT_DIRECTION_LTR);
    applyWindowBackground(context, resources, root);

    LayoutInflater inflater = LayoutInflater.from(context).cloneInContext(context);
    Creator creator = new Creator(inflater, loader, resources, context, appPackage);
    inflater.setFactory2(creator);
    try (XmlResourceParser layout = assets.openXmlResourceParser(overlayCookie, layoutFile)) {
      inflater.inflate(layout, root, true);
    }

    root.measure(
        View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY),
        View.MeasureSpec.makeMeasureSpec(height, View.MeasureSpec.EXACTLY));
    root.layout(0, 0, width, height);
    Bitmap bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888);
    root.draw(new Canvas(bitmap));
    try (OutputStream stream = new FileOutputStream(new File(outPng))) {
      bitmap.compress(Bitmap.CompressFormat.PNG, 100, stream);
    } finally {
      bitmap.recycle();
    }

    List<Integer> orders = new ArrayList<>();
    List<Integer> rects = new ArrayList<>();
    collect(root, 0, 0, creator.order, orders, rects);
    out.putIntArray(PreviewProtocol.ORDERS, toArray(orders));
    out.putIntArray(PreviewProtocol.RECTS, toArray(rects));
  }

  private static void applyWindowBackground(Context context, Resources resources, FrameLayout root) {
    TypedValue value = new TypedValue();
    if (!context.getTheme().resolveAttribute(android.R.attr.windowBackground, value, true)) {
      return;
    }
    if (value.type >= TypedValue.TYPE_FIRST_COLOR_INT && value.type <= TypedValue.TYPE_LAST_COLOR_INT) {
      root.setBackgroundColor(value.data);
    } else if (value.resourceId != 0) {
      try {
        root.setBackground(resources.getDrawable(value.resourceId, context.getTheme()));
      } catch (Resources.NotFoundException e) {
        // A window background that cannot be read leaves the preview transparent.
      }
    }
  }

  private static int[] toArray(List<Integer> list) {
    int[] array = new int[list.size()];
    for (int i = 0; i < array.length; i++) {
      array[i] = list.get(i);
    }
    return array;
  }

  /** The rectangles of the views the inflater created, in the space of the root. */
  private static void collect(
      View view, int left, int top, Map<View, Integer> order, List<Integer> orders, List<Integer> rects) {
    Integer number = order.get(view);
    if (number != null && view.getVisibility() != View.GONE) {
      orders.add(number);
      rects.add(left);
      rects.add(top);
      rects.add(left + view.getWidth());
      rects.add(top + view.getHeight());
    }
    if (view instanceof ViewGroup && view.getVisibility() != View.GONE) {
      ViewGroup group = (ViewGroup) view;
      for (int i = 0; i < group.getChildCount(); i++) {
        View child = group.getChildAt(i);
        collect(
            child,
            left + child.getLeft() - group.getScrollX(),
            top + child.getTop() - group.getScrollY(),
            order,
            orders,
            rects);
      }
    }
  }

  /**
   * Creates the views of the layout. It numbers them in document order, and puts a labelled box
   * where a class of the project cannot be created, so that one broken view does not blank the
   * preview. With an AppCompat theme the views are made by the AppCompat inflater of the project,
   * which is what turns {@code <Button>} into a MaterialButton in a Material app.
   */
  private static final class Creator implements LayoutInflater.Factory2 {
    final Map<View, Integer> order = new IdentityHashMap<>();
    private final LayoutInflater inflater;
    private final Resources resources;
    private int counter;
    private Object appCompat;
    private Method appCompatCreate;

    Creator(LayoutInflater inflater, ClassLoader loader, Resources resources, Context context, String pkg) {
      this.inflater = inflater;
      this.resources = resources;
      try {
        if (pkg != null && isAppCompatTheme(context, resources, pkg)) {
          String name = "androidx.appcompat.app.AppCompatViewInflater";
          int attr = resources.getIdentifier("viewInflaterClass", "attr", pkg);
          TypedValue value = new TypedValue();
          if (attr != 0 && context.getTheme().resolveAttribute(attr, value, true) && value.string != null) {
            name = value.string.toString();
          }
          Class<?> base = loader.loadClass("androidx.appcompat.app.AppCompatViewInflater");
          Constructor<?> constructor = loader.loadClass(name).getDeclaredConstructor();
          constructor.setAccessible(true);
          appCompat = constructor.newInstance();
          appCompatCreate =
              base.getDeclaredMethod(
                  "createView",
                  View.class,
                  String.class,
                  Context.class,
                  AttributeSet.class,
                  boolean.class,
                  boolean.class,
                  boolean.class,
                  boolean.class);
          appCompatCreate.setAccessible(true);
        }
      } catch (Throwable t) {
        appCompat = null;
        appCompatCreate = null;
      }
    }

    private static boolean isAppCompatTheme(Context context, Resources resources, String pkg) {
      int attr = resources.getIdentifier("windowActionBar", "attr", pkg);
      return attr != 0 && context.getTheme().resolveAttribute(attr, new TypedValue(), true);
    }

    @Override
    public View onCreateView(View parent, String name, Context context, AttributeSet attrs) {
      int number = counter++;
      View view = null;
      try {
        if (appCompatCreate != null) {
          try {
            view = (View) appCompatCreate.invoke(appCompat, parent, name, context, attrs, false, true, true, true);
          } catch (InvocationTargetException | IllegalAccessException e) {
            view = null;
          }
        }
        if (view == null) {
          view = create(name, context, attrs);
        }
      } catch (Throwable t) {
        view = placeholder(name, context, t);
      }
      order.put(view, number);
      return view;
    }

    @Override
    public View onCreateView(String name, Context context, AttributeSet attrs) {
      return onCreateView(null, name, context, attrs);
    }

    private View create(String name, Context context, AttributeSet attrs) throws Exception {
      if (name.indexOf('.') >= 0) {
        return build(name, null, context, attrs);
      }
      Exception last = null;
      for (String prefix : FRAMEWORK_PREFIXES) {
        try {
          return build(name, prefix, context, attrs);
        } catch (Exception e) {
          last = e;
        }
      }
      throw last;
    }

    private View build(String name, String prefix, Context context, AttributeSet attrs) throws Exception {
      if (Build.VERSION.SDK_INT >= 29) {
        return inflater.createView(context, name, prefix, attrs);
      }
      return inflater.createView(name, prefix, attrs);
    }

    private View placeholder(String name, Context context, Throwable cause) {
      FrameLayout box = new FrameLayout(context);
      box.setBackgroundColor(0x33FF5252);
      TextView label = new TextView(context);
      label.setText(name.substring(name.lastIndexOf('.') + 1));
      label.setTextSize(11);
      label.setTextColor(0xFFB71C1C);
      label.setGravity(Gravity.CENTER);
      box.addView(label, new FrameLayout.LayoutParams(-2, -2, Gravity.CENTER));
      box.setMinimumHeight((int) (32 * resources.getDisplayMetrics().density));
      box.setMinimumWidth((int) (64 * resources.getDisplayMetrics().density));
      return box;
    }
  }
}
