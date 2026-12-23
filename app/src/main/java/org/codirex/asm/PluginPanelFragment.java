package org.codirex.asm;

import android.content.Context;
import android.os.Bundle;
import android.util.Log;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.fragment.app.FragmentFactory;

/**
 * Holds the fragment a plugin's panel makes (ADR-0049). The plugin's fragment class cannot be found
 * by the app's class loader, so after the app was killed the saved state of the child is given an
 * empty stand-in, and the panel is made again from the plugin.
 */
public final class PluginPanelFragment extends Fragment {

  private static final String TAG = "Plugins";
  private static final String ARG_PLUGIN = "plugin";
  private static final String ARG_PANEL = "panel";
  private static final String ARG_TITLE = "title";

  static PluginPanelFragment of(String pluginId, String panelId, String title) {
    PluginPanelFragment fragment = new PluginPanelFragment();
    Bundle args = new Bundle();
    args.putString(ARG_PLUGIN, pluginId);
    args.putString(ARG_PANEL, panelId);
    args.putString(ARG_TITLE, title);
    fragment.setArguments(args);
    return fragment;
  }

  @Override
  public void onAttach(@NonNull Context context) {
    super.onAttach(context);
    getChildFragmentManager()
        .setFragmentFactory(
            new FragmentFactory() {
              @NonNull
              @Override
              public Fragment instantiate(@NonNull ClassLoader classLoader, @NonNull String className) {
                try {
                  return super.instantiate(classLoader, className);
                } catch (Fragment.InstantiationException e) {
                  return new Fragment();
                }
              }
            });
  }

  @Nullable
  @Override
  public View onCreateView(
      @NonNull LayoutInflater inflater,
      @Nullable ViewGroup container,
      @Nullable Bundle savedInstanceState) {
    return inflater.inflate(R.layout.fragment_plugin_panel, container, false);
  }

  @Override
  public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
    Bundle args = requireArguments();
    requireActivity().setTitle(args.getString(ARG_TITLE, ""));
    TextView message = view.findViewById(R.id.plugin_panel_message);

    PluginSupport support = ((MainActivity) requireActivity()).pluginSupport();
    Fragment panel = support == null ? null : support.createPanel(args.getString(ARG_PLUGIN, ""), args.getString(ARG_PANEL, ""));
    if (panel == null) {
      message.setVisibility(View.VISIBLE);
      removeChildren();
      return;
    }
    try {
      getChildFragmentManager()
          .beginTransaction()
          .replace(R.id.plugin_panel_container, panel)
          .commitNowAllowingStateLoss();
    } catch (RuntimeException e) {
      Log.w(TAG, args.getString(ARG_PLUGIN) + ": the panel failed to open", e);
      message.setVisibility(View.VISIBLE);
      removeChildren();
    }
  }

  private void removeChildren() {
    try {
      androidx.fragment.app.FragmentTransaction transaction = getChildFragmentManager().beginTransaction();
      for (Fragment child : getChildFragmentManager().getFragments()) {
        transaction.remove(child);
      }
      transaction.commitNowAllowingStateLoss();
    } catch (RuntimeException e) {
      Log.w(TAG, "could not clear the panel", e);
    }
  }
}
