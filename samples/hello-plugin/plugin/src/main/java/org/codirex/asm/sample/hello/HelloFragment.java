package org.codirex.asm.sample.hello;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.TextView;
import androidx.fragment.app.Fragment;

/** The sample's panel. Its layout comes from this module's res/ through the plugin's context. */
public final class HelloFragment extends Fragment {

  private Context resources;
  private SharedPreferences preferences;

  static HelloFragment create(Context resources, SharedPreferences preferences) {
    HelloFragment fragment = new HelloFragment();
    fragment.resources = resources;
    fragment.preferences = preferences;
    return fragment;
  }

  @Override
  public View onCreateView(LayoutInflater host, ViewGroup container, Bundle savedInstanceState) {
    // Inflate with the plugin's context, not the IDE's, or the layout's ids would not be found.
    View view = LayoutInflater.from(resources).inflate(R.layout.panel_hello, container, false);
    final TextView text = view.findViewById(R.id.greeting);
    text.setText(HelloPlugin.greeting(resources, preferences));
    Button refresh = view.findViewById(R.id.refresh);
    refresh.setOnClickListener(v -> text.setText(HelloPlugin.greeting(resources, preferences)));
    return view;
  }
}
