package com.n100.toolkit;

import android.app.Activity;
import android.os.Build;
import android.os.Bundle;
import android.view.Gravity;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

public class MainActivity extends Activity {
    private String row(String label, String value) {
        return label + ": " + value + "\n";
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        StringBuilder info = new StringBuilder();
        info.append("N100 Ultimate Toolkit\n");
        info.append("Starter version 0.1.0\n\n");
        info.append("DEVICE INFORMATION\n");
        info.append(row("Manufacturer", Build.MANUFACTURER));
        info.append(row("Brand", Build.BRAND));
        info.append(row("Model", Build.MODEL));
        info.append(row("Device", Build.DEVICE));
        info.append(row("Product", Build.PRODUCT));
        info.append(row("Android version", Build.VERSION.RELEASE));
        info.append(row("SDK", String.valueOf(Build.VERSION.SDK_INT)));
        info.append(row("Build ID", Build.DISPLAY));
        info.append("\nDevice target: OnePlus Nord N100 (B2013)\n\n");
        info.append("This starter only reads Android build information. "
                + "It does not perform flashing, unlocking or rooting.");

        TextView text = new TextView(this);
        text.setText(info.toString());
        text.setTextSize(17);
        text.setPadding(28, 28, 28, 28);
        text.setTextIsSelectable(true);

        ScrollView scroll = new ScrollView(this);
        scroll.addView(text);
        setContentView(scroll);
    }
}
