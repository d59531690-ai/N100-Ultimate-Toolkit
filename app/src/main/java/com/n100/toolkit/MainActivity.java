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
import android.graphics.Typeface;
import android.graphics.Color;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;
import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.Map;

public class MainActivity extends Activity {
    private static final int REQUEST_EXPORT_LOG = 7101;
    private LinearLayout content;
    private TextView usbResult, rootResult;
    private int dp(float v) { return (int)(v * getResources().getDisplayMetrics().density + 0.5f); }

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        ScrollView scroll = new ScrollView(this);
        content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(dp(18), dp(18), dp(18), dp(24));
        content.setBackgroundColor(Color.rgb(246,248,251));
        scroll.addView(content);
        setContentView(scroll);

        title("N100 Ultimate Toolkit");
        subtitle("Version 9.0 • OnePlus Nord N100 BE2013 / bengal");

        section("CONNECTED CONTROLLER");
        info("Android device", Build.MANUFACTURER + " " + Build.MODEL);
        info("Android version", Build.VERSION.RELEASE + " (SDK " + Build.VERSION.SDK_INT + ")");
        info("Build fingerprint", Build.FINGERPRINT);

        section("USB / OTG");
        usbResult = info("USB devices", "Not scanned yet");
        addButton("SCAN USB DEVICES", v -> scanUsb());

        section("EXTERNAL SD CARD");
        paragraph("Open the SD Card Manager for the external card identified by UUID 5B1E-858F. It includes a Termux command generator for verified FAT32 formatting and deletion of one explicitly named SD-card folder.");
        addButton("OPEN SD CARD MANAGER", v -> {
            try { startActivity(new Intent(this, SdCardManagerActivity.class)); }
            catch (Exception e) { ToolkitApplication.logEvent(this, "SD Card Manager launch failed.", e); Toast.makeText(this, "SD Card Manager launch failed: " + e, Toast.LENGTH_LONG).show(); }
        });
        addButton("EXPORT ERROR LOG (.TXT) TO PICKED LOCATION", v -> exportErrorLog());

        section("ROOT CHECK — CONTROLLER ONLY");
        rootResult = info("Root status", "Not checked");
        addButton("CHECK ROOT ACCESS", v -> checkRoot());

        section("ADB — N100 ANDROID MODE");
        paragraph("Run these copied commands in Termux on the Lenovo controller. Connect the N100 by USB, enable USB debugging and approve the computer. These commands read device properties and partition links; they do not write to the phone.");
        addButton("COPY ADB DEVICE + PARTITION INVENTORY", v -> copy(
            "echo '===== ADB DEVICES ====='\nadb devices -l\n" +
            "echo '===== DEVICE IDENTITY ====='\nadb shell getprop ro.product.model\nadb shell getprop ro.product.device\nadb shell getprop ro.build.fingerprint\nadb shell getprop ro.build.version.release\nadb shell getprop ro.build.version.security_patch\n" +
            "echo '===== BOOT / SLOT ====='\nadb shell getprop ro.boot.slot_suffix\nadb shell getprop ro.boot.flash.locked\nadb shell getprop ro.boot.verifiedbootstate\n" +
            "echo '===== PARTITION LINKS ====='\nadb shell ls -l /dev/block/by-name\n" +
            "echo '===== BLOCK DEVICES (READ-ONLY SYSFS) ====='\nadb shell 'for x in /sys/class/block/*; do [ -r $x/size ] && echo $x size=$(cat $x/size); done'\n"));
        addButton("COPY ADB REBOOT TO BOOTLOADER", v -> copy("adb reboot bootloader"));

        section("FASTBOOT — BOOTLOADER MODE");
        paragraph("After the phone enters bootloader mode, run the following in Termux. getvar commands query the bootloader; they do not flash or erase anything.");
        addButton("COPY FASTBOOT PARTITION INVENTORY", v -> copy(
            "echo '===== FASTBOOT DEVICE ====='\nfastboot devices\n" +
            "echo '===== BOOTLOADER / SLOT ====='\nfastboot getvar product\nfastboot getvar unlocked\nfastboot getvar secure\nfastboot getvar current-slot\nfastboot getvar slot-count\n" +
            "echo '===== ALL BOOTLOADER VARIABLES ====='\nfastboot getvar all 2>&1\n"));
        addButton("COPY SAFE REBOOT TO ANDROID", v -> copy("fastboot reboot"));

        section("OTA PACKAGE — INSPECT / VERIFY");
        paragraph("Previously inspected package on the Lenovo controller. The ZIP test and payload SHA-256 were consistent with the payload_properties.txt FILE_HASH. This does not independently prove the signing certificate's authenticity or guarantee that the package is safe to flash.");
        info("OTA file", "OnePlusN100Oxygen_14.E.35_OTA_0350_all_2310092319_b70dad0213f54d0f.zip");
        info("Package metadata", "OnePlusN100Oxygen_14.E.35_GLO_0350_2310092319 • pre-device OnePlusN100 • Android 11 • patch 2023-10-05");
        info("ZIP SHA-256", "d890682b7b64d1b144ce7e69c539feaa43809b4c867004150eb137722a979e4d");
        info("payload.bin SHA-256", "f15e980e6313f296313b155c67c84c9cd9e1df996d16cedac3a0fd8b733632e2");
        addButton("COPY OTA ZIP INTEGRITY CHECK", v -> copy(
            "FILE='/storage/emulated/0/Download/OnePlusN100Oxygen_14.E.35_OTA_0350_all_2310092319_b70dad0213f54d0f.zip'\n" +
            "echo '===== FILE ====='\nls -lh \"$FILE\"\n" +
            "echo '===== ZIP TEST ====='\nunzip -t \"$FILE\"\n" +
            "echo '===== ZIP SHA256 ====='\nsha256sum \"$FILE\"\n" +
            "echo '===== OTA METADATA ====='\nunzip -p \"$FILE\" META-INF/com/android/metadata\n" +
            "echo '===== PAYLOAD PROPERTIES ====='\nunzip -p \"$FILE\" payload_properties.txt\n" +
            "echo '===== PAYLOAD SHA256 ====='\nunzip -p \"$FILE\" payload.bin | sha256sum\n"));
        addButton("OPEN UBUNTU TOUCH DEVICE PAGE", v -> openUrl("https://devices.ubuntu-touch.io/device/billie2/"));
        addButton("OPEN EU OXYGENOS FIRMWARE SOURCE", v -> openUrl("https://onepluscommunityserver.com/list/Unbrick_Tools/OnePlus_Nord_N100/EU_BE83BA/Q/OnePlus_Nord_N100_EU_OxygenOS_10.5.2.zip"));

        section("SAFETY / LIMITATIONS");
        paragraph("This app is a command helper, not an ADB/Fastboot engine. It does not scan or connect to the phone by itself, does not create a complete GPT start-LBA map, and has no flash, erase, format, bootloader-unlock or partition-write buttons. The Lenovo controller's root access does not mean the N100 is rooted. Verify model, region, slot, image and checksum before any future manual flashing. Back up data first.");
        scanUsb();
    }

    private void exportErrorLog() {
        StringBuilder report = new StringBuilder();
        report.append("N100 Ultimate Toolkit diagnostic/error log\n");
        report.append("Generated: ").append(new java.text.SimpleDateFormat("yyyy-MM-dd HH:mm:ss z", java.util.Locale.US).format(new java.util.Date())).append("\n");
        report.append("App: N100 Ultimate Toolkit 9.0 (versionCode 9)\n");
        report.append("Device: ").append(Build.MANUFACTURER).append(" ").append(Build.MODEL).append("\n");
        report.append("Android: ").append(Build.VERSION.RELEASE).append(" (SDK ").append(Build.VERSION.SDK_INT).append(")\n");
        report.append("Fingerprint: ").append(Build.FINGERPRINT).append("\n\n");
        File crashFile = new File(getFilesDir(), "toolkit_error_log.txt");
        report.append("===== STORED DIAGNOSTIC / ERROR LOG =====\n");
        if (crashFile.exists()) {
            try (FileInputStream in = new FileInputStream(crashFile);
                 ByteArrayOutputStream out = new ByteArrayOutputStream()) {
                byte[] buffer = new byte[4096];
                int n;
                while ((n = in.read(buffer)) != -1) out.write(buffer, 0, n);
                report.append(out.toString("UTF-8"));
            } catch (Exception e) {
                report.append("Unable to read crash log: ").append(e).append("\n");
            }
        } else {
            report.append("No uncaught crash has been captured by this app yet.\n");
        }
        report.append("\n===== NOTES =====\n");
        report.append("This export contains app-captured uncaught exceptions, caught operation errors, Termux service launch failures, and basic device information. Termux format output is saved to ~/N100-SD-format-log.txt and folder deletion output to ~/N100-SD-delete-log.txt. It does not include unrestricted system logcat.\n");
        Intent intent = new Intent(Intent.ACTION_CREATE_DOCUMENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.setType("text/plain");
        intent.putExtra(Intent.EXTRA_TITLE, "N100-Toolkit-error-log.txt");
        exportText = report.toString();
        try { startActivityForResult(intent, REQUEST_EXPORT_LOG); }
        catch (Exception e) { Toast.makeText(this, "Could not open save picker: " + e, Toast.LENGTH_LONG).show(); }
    }

    private String exportText;

    @Override protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == REQUEST_EXPORT_LOG && resultCode == RESULT_OK && data != null && data.getData() != null) {
            try (java.io.OutputStream out = getContentResolver().openOutputStream(data.getData(), "wt")) {
                if (out == null) throw new IOException("Destination could not be opened");
                out.write((exportText == null ? "No report data." : exportText).getBytes("UTF-8"));
                out.flush();
                Toast.makeText(this, "Error log TXT saved.", Toast.LENGTH_LONG).show();
            } catch (Exception e) {
                Toast.makeText(this, "Log export failed: " + e, Toast.LENGTH_LONG).show();
            }
        }
    }

    private void title(String s) {
        TextView t = new TextView(this); t.setText(s); t.setTextSize(25);
        t.setTypeface(Typeface.DEFAULT, Typeface.BOLD); t.setTextColor(Color.rgb(20,35,55)); content.addView(t);
    }
    private void subtitle(String s) {
        TextView t = new TextView(this); t.setText(s); t.setTextSize(14); t.setTextColor(Color.DKGRAY);
        t.setPadding(0,dp(4),0,dp(14)); content.addView(t);
    }
    private void section(String s) {
        TextView t = new TextView(this); t.setText(s); t.setTextSize(13);
        t.setTypeface(Typeface.DEFAULT,Typeface.BOLD); t.setTextColor(Color.rgb(25,92,145));
        t.setPadding(0,dp(18),0,dp(7)); content.addView(t);
    }
    private TextView info(String label, String value) {
        TextView t = new TextView(this); t.setText(label + "\n" + value); t.setTextSize(14);
        t.setTextColor(Color.rgb(35,45,55)); t.setPadding(dp(12),dp(9),dp(12),dp(9)); t.setBackgroundColor(Color.WHITE);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1,-2); lp.bottomMargin=dp(7); content.addView(t,lp); return t;
    }
    private void paragraph(String s) {
        TextView t = new TextView(this); t.setText(s); t.setTextSize(14);
        t.setTextColor(Color.rgb(50,60,70)); t.setPadding(0,dp(2),0,dp(9)); content.addView(t);
    }
    private void addButton(String label, View.OnClickListener listener) {
        Button b = new Button(this); b.setText(label); b.setOnClickListener(listener);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1,-2); lp.bottomMargin=dp(7); content.addView(b,lp);
    }
    private void scanUsb() {
        UsbManager manager=(UsbManager)getSystemService(Context.USB_SERVICE);
        Map<String,UsbDevice> devices=manager.getDeviceList(); StringBuilder out=new StringBuilder();
        if(devices.isEmpty()) out.append("No USB devices detected. Connect the N100 using a USB-OTG adapter.");
        else for(UsbDevice d:devices.values()) out.append(d.getDeviceName()).append("\nVID: 0x")
            .append(Integer.toHexString(d.getVendorId())).append(" PID: 0x").append(Integer.toHexString(d.getProductId()))
            .append("\nClass: ").append(d.getDeviceClass()).append(" Interfaces: ").append(d.getInterfaceCount()).append("\n\n");
        usbResult.setText("USB devices\n"+out);
    }
    private void checkRoot() {
        try {
            Process p=Runtime.getRuntime().exec(new String[]{"su","-c","id"});
            BufferedReader r=new BufferedReader(new InputStreamReader(p.getInputStream()));
            String line=r.readLine(); int code=p.waitFor();
            rootResult.setText(code==0 && line!=null && line.contains("uid=0") ? "Root available on this controller\n"+line : "Root not granted or unavailable on this controller");
        } catch(Exception e) { rootResult.setText("Root check failed: "+e.getMessage()); }
    }
    private void copy(String value) {
        ClipboardManager cm=(ClipboardManager)getSystemService(CLIPBOARD_SERVICE);
        cm.setPrimaryClip(ClipData.newPlainText("N100 Toolkit commands",value));
        Toast.makeText(this,"Commands copied. Paste into Termux.",Toast.LENGTH_LONG).show();
    }
    private void openUrl(String url) {
        try { startActivity(new Intent(Intent.ACTION_VIEW,Uri.parse(url))); }
        catch(Exception e) { Toast.makeText(this,"Could not open link",Toast.LENGTH_SHORT).show(); }
    }
}