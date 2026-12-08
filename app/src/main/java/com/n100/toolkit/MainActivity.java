package com.n100.toolkit;

import android.app.Activity;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.hardware.usb.UsbDevice;
import android.hardware.usb.UsbManager;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.graphics.Typeface;
import android.graphics.Color;
import android.widget.Toast;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.util.Map;

public class MainActivity extends Activity {
    private LinearLayout content;
    private TextView usbResult;
    private TextView rootResult;

    private int dp(float v) {
        return (int) (v * getResources().getDisplayMetrics().density + 0.5f);
    }

    @Override
    public void onCreate(Bundle state) {
        super.onCreate(state);

        ScrollView scroll = new ScrollView(this);
        content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(dp(18), dp(18), dp(18), dp(24));
        content.setBackgroundColor(Color.rgb(246, 248, 251));
        scroll.addView(content);
        setContentView(scroll);

        title("N100 Ultimate Toolkit");
        subtitle("Version 3.0 • OnePlus Nord N100 BE2013");

        section("CONTROL DEVICE");
        info("Android device", Build.MANUFACTURER + " " + Build.MODEL);
        info("Android version", Build.VERSION.RELEASE + " (SDK " + Build.VERSION.SDK_INT + ")");
        info("Build fingerprint", Build.FINGERPRINT);

        section("USB / OTG");
        usbResult = info("USB devices", "Not scanned yet");
        addButton("SCAN USB DEVICES", v -> scanUsb());

        section("ROOT CHECK");
        rootResult = info("Magisk / root", "Not checked");
        addButton("CHECK ROOT ACCESS", v -> checkRoot());

        section("ADB / FASTBOOT");
        paragraph("This app does not contain its own ADB or Fastboot engine. Run these commands in Termux on the Lenovo controller. Connect the N100 with USB-OTG and approve the USB debugging prompt.");
        addButton("COPY ADB CHECK COMMANDS", v -> copy(
                "adb kill-server\nadb start-server\nadb devices -l\n" +
                "adb shell getprop ro.product.model\n" +
                "adb shell getprop ro.build.version.release\n" +
                "adb shell getprop ro.boot.flash.locked\n"));
        addButton("COPY FASTBOOT STATUS COMMANDS", v -> copy(
                "adb reboot bootloader\n" +
                "fastboot devices\n" +
                "fastboot getvar product\n" +
                "fastboot getvar unlocked\n" +
                "fastboot getvar current-slot\n" +
                "fastboot getvar secure\n"));
        addButton("COPY REBOOT TO ANDROID COMMAND", v -> copy("fastboot reboot"));

        section("FIRMWARE / UBUNTU TOUCH");
        paragraph("Preparation links only. This toolkit does not download, unlock, erase, or flash firmware. Verify the exact BE2013 package and installation instructions before changing partitions.");
        addButton("OPEN UBUNTU TOUCH DEVICE PAGE", v ->
                openUrl("https://devices.ubuntu-touch.io/device/billie2/"));
        addButton("OPEN EU OXYGENOS FIRMWARE SOURCE", v ->
                openUrl("https://onepluscommunityserver.com/list/Unbrick_Tools/OnePlus_Nord_N100/EU_BE83BA/Q/OnePlus_Nord_N100_EU_OxygenOS_10.5.2.zip"));

        section("SAFETY");
        paragraph("Bootloader unlocking normally erases user data. Never flash a partition image unless its device, slot, build and checksum have been verified. Keep a complete backup. This app intentionally has no one-tap flashing or partition-erasing controls.");

        scanUsb();
    }

    private void title(String s) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextSize(25);
        t.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        t.setTextColor(Color.rgb(20, 35, 55));
        content.addView(t);
    }

    private void subtitle(String s) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextSize(14);
        t.setTextColor(Color.DKGRAY);
        t.setPadding(0, dp(4), 0, dp(14));
        content.addView(t);
    }

    private void section(String s) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextSize(13);
        t.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        t.setTextColor(Color.rgb(25, 92, 145));
        t.setPadding(0, dp(18), 0, dp(7));
        content.addView(t);
    }

    private TextView info(String label, String value) {
        TextView t = new TextView(this);
        t.setText(label + "\n" + value);
        t.setTextSize(14);
        t.setTextColor(Color.rgb(35, 45, 55));
        t.setPadding(dp(12), dp(9), dp(12), dp(9));
        t.setBackgroundColor(Color.WHITE);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = dp(7);
        content.addView(t, lp);
        return t;
    }

    private void paragraph(String s) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextSize(14);
        t.setTextColor(Color.rgb(50, 60, 70));
        t.setPadding(0, dp(2), 0, dp(9));
        content.addView(t);
    }

    private void addButton(String label, View.OnClickListener listener) {
        Button b = new Button(this);
        b.setText(label);
        b.setOnClickListener(listener);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = dp(7);
        content.addView(b, lp);
    }

    private void scanUsb() {
        UsbManager manager = (UsbManager) getSystemService(Context.USB_SERVICE);
        Map<String, UsbDevice> devices = manager.getDeviceList();
        StringBuilder out = new StringBuilder();
        if (devices.isEmpty()) {
            out.append("No USB devices detected.\nConnect the N100 using a USB-OTG adapter.");
        } else {
            for (UsbDevice d : devices.values()) {
                out.append(d.getDeviceName())
                   .append("\nVID: 0x").append(Integer.toHexString(d.getVendorId()))
                   .append("  PID: 0x").append(Integer.toHexString(d.getProductId()))
                   .append("\nClass: ").append(d.getDeviceClass())
                   .append("  Interfaces: ").append(d.getInterfaceCount())
                   .append("\n\n");
            }
        }
        usbResult.setText("USB devices\n" + out);
    }

    private void checkRoot() {
        try {
            Process p = Runtime.getRuntime().exec(new String[]{"su", "-c", "id"});
            BufferedReader r = new BufferedReader(new InputStreamReader(p.getInputStream()));
            String line = r.readLine();
            int code = p.waitFor();
            if (code == 0 && line != null && line.contains("uid=0")) {
                rootResult.setText("Magisk / root\nROOT AVAILABLE\n" + line);
            } else {
                rootResult.setText("Magisk / root\nRoot not granted or unavailable");
            }
        } catch (Exception e) {
            rootResult.setText("Magisk / root\nCould not check: " + e.getMessage());
        }
    }

    private void copy(String value) {
        ClipboardManager cm = (ClipboardManager) getSystemService(CLIPBOARD_SERVICE);
        cm.setPrimaryClip(ClipData.newPlainText("N100 Toolkit commands", value));
        Toast.makeText(this, "Commands copied. Paste into Termux.", Toast.LENGTH_LONG).show();
    }

    private void openUrl(String url) {
        try {
            startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url)));
        } catch (Exception e) {
            Toast.makeText(this, "Could not open link", Toast.LENGTH_SHORT).show();
        }
    }
}
