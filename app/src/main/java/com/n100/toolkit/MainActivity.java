package com.n100.toolkit;

import android.app.Activity;
import android.os.Build;
import android.os.Bundle;
import android.hardware.usb.UsbDevice;
import android.hardware.usb.UsbManager;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import java.util.HashMap;

public class MainActivity extends Activity {
    private LinearLayout layout;
    private TextView usbStatus;

    private TextView createText(String value, int size) {
        TextView t = new TextView(this);
        t.setText(value);
        t.setTextSize(size);
        t.setPadding(20, 14, 20, 14);
        return t;
    }

    private void addSection(String title) {
        TextView t = createText(title, 20);
        t.setGravity(Gravity.CENTER_VERTICAL);
        layout.addView(t);
    }

    private void addButton(String title, View.OnClickListener listener) {
        Button b = new Button(this);
        b.setText(title);
        b.setOnClickListener(listener);
        layout.addView(b);
    }

    private void refreshUsb() {
        UsbManager manager = (UsbManager) getSystemService(USB_SERVICE);
        HashMap<String, UsbDevice> devices = manager.getDeviceList();
        StringBuilder result = new StringBuilder();
        result.append("USB devices found: ").append(devices.size()).append("\n\n");

        if (devices.isEmpty()) {
            result.append("No USB devices detected.\n");
            result.append("Connect the OnePlus using a USB OTG adapter and data cable.");
        } else {
            for (UsbDevice device : devices.values()) {
                result.append("Device: ").append(device.getDeviceName()).append("\n");
                result.append("Vendor ID: 0x")
                    .append(Integer.toHexString(device.getVendorId())).append("\n");
                result.append("Product ID: 0x")
                    .append(Integer.toHexString(device.getProductId())).append("\n");
                result.append("USB class: ").append(device.getDeviceClass()).append("\n\n");
            }
            result.append("USB detection does not confirm ADB or Fastboot communication.");
        }
        usbStatus.setText(result.toString());
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        layout = new LinearLayout(this);
        layout.setOrientation(LinearLayout.VERTICAL);
        layout.setPadding(12, 12, 12, 12);

        ScrollView scroll = new ScrollView(this);
        scroll.addView(layout);
        setContentView(scroll);

        addSection("N100 ULTIMATE TOOLKIT");
        layout.addView(createText("Version 2.0", 16));

        addSection("DEVICE INFORMATION");
        StringBuilder info = new StringBuilder();
        info.append("Manufacturer: ").append(Build.MANUFACTURER).append("\n");
        info.append("Brand: ").append(Build.BRAND).append("\n");
        info.append("Model: ").append(Build.MODEL).append("\n");
        info.append("Device: ").append(Build.DEVICE).append("\n");
        info.append("Product: ").append(Build.PRODUCT).append("\n");
        info.append("Android: ").append(Build.VERSION.RELEASE).append("\n");
        info.append("SDK: ").append(Build.VERSION.SDK_INT).append("\n");
        info.append("Build: ").append(Build.DISPLAY);
        layout.addView(createText(info.toString(), 15));

        addSection("USB CONNECTION");
        usbStatus = createText("Press Refresh to scan USB devices.", 15);
        layout.addView(usbStatus);
        addButton("REFRESH USB DEVICES", v -> refreshUsb());

        addSection("ADB CONNECTION");
        layout.addView(createText(
            "Enable USB debugging or Wireless debugging on the OnePlus Nord N100. "
            + "This release provides connection guidance only; it does not yet run ADB commands.",
            15
        ));

        addSection("FASTBOOT");
        layout.addView(createText(
            "Fastboot is used when the OnePlus is in bootloader mode. "
            + "This release does not execute Fastboot or firmware-flashing commands.",
            15
        ));

        addSection("SUPPORTED TARGET");
        layout.addView(createText(
            "OnePlus Nord N100\nModel: B2013\nDevice family: billie2",
            15
        ));

        addSection("SAFETY");
        layout.addView(createText(
            "This version reads the control phone's Android build information and detects "
            + "USB devices exposed to Android. It does not unlock the bootloader, root, "
            + "back up partitions or flash firmware.",
            14
        ));
    }
}
