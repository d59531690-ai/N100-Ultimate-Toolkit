package com.n100.toolkit;

import android.app.Activity;
import android.app.AlertDialog;
import android.os.Bundle;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

public class SdCardManagerActivity extends Activity {
    private static final String UUID = "5B1E-858F";
    private LinearLayout content;
    private EditText folderInput;

    private int dp(float v) {
        return (int)(v * getResources().getDisplayMetrics().density + 0.5f);
    }

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        ScrollView scroll = new ScrollView(this);
        content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(dp(16), dp(16), dp(16), dp(24));
        scroll.addView(content);
        setContentView(scroll);

        heading("External SD Card — Termux Tools");
        text("Card identity: UUID " + UUID + "\nPartition: /dev/block/mmcblk0p1\nTarget filesystem: FAT32, label N100SD");
        text("This screen generates commands only. It does not format or delete anything itself. Paste the copied command block into Termux and review its checks.");

        heading("1. Install Termux tools + format the SD card");
        text("Copies ONE complete Termux block. It updates Termux packages, installs the required tools, checks that the exact external SD card is present, unmounts it, formats only /dev/block/mmcblk0p1, verifies FAT32 + N100SD, then asks Android to mount it again. It stops if the card identity or unmount check fails.");
        button("COPY COMPLETE TERMUX SETUP + FAT32 FORMAT BLOCK", v -> copyCommands(formatCommandBlock()));

        heading("2. Generate a command to delete ONE folder");
        text("Enter a folder name relative to the SD card root (example: OldBackup) OR paste its full path (example: /storage/" + UUID + "/OldBackup). The generated Termux command will refuse the card root, paths outside this card, missing folders, and symbolic links. It asks you to type DELETE before removing that folder only.");
        folderInput = new EditText(this);
        folderInput.setSingleLine(false);
        folderInput.setMinLines(2);
        folderInput.setTextSize(15);
        folderInput.setHint("Folder name or full SD-card folder path");
        content.addView(folderInput, new LinearLayout.LayoutParams(-1, -2));
        button("GENERATE + COPY FOLDER DELETE COMMAND", v -> {
            String value = folderInput.getText().toString().trim();
            if (value.isEmpty()) {
                Toast.makeText(this, "Enter a folder name or full path first.", Toast.LENGTH_LONG).show();
                return;
            }
            copyCommands(deleteCommandBlock(value));
            new AlertDialog.Builder(this)
                .setTitle("Command copied")
                .setMessage("Paste the command into Termux. It will show the resolved folder and require you to type DELETE before removing it. Nothing has been deleted by the app.")
                .setPositiveButton("OK", null).show();
        });

        heading("3. Diagnostic log");
        text("The format command saves full output and errors to ~/N100-SD-format-log.txt in Termux. If formatting stops, copy or share that TXT log so the exact failure can be diagnosed.");
        button("COPY COMMAND TO SHOW FORMAT LOG", v -> copyCommands("cat ~/N100-SD-format-log.txt 2>&1"));
        button("BACK", v -> finish());
    }

    private void heading(String value) {
        TextView t = new TextView(this);
        t.setText(value);
        t.setTextSize(20);
        t.setPadding(0, dp(12), 0, dp(8));
        content.addView(t);
    }

    private void text(String value) {
        TextView t = new TextView(this);
        t.setText(value);
        t.setTextSize(14);
        t.setPadding(0, dp(4), 0, dp(10));
        content.addView(t);
    }

    private void button(String value, View.OnClickListener action) {
        Button b = new Button(this);
        b.setText(value);
        b.setOnClickListener(action);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.bottomMargin = dp(8);
        content.addView(b, lp);
    }

    private void copyCommands(String value) {
        ClipboardManager cm = (ClipboardManager)getSystemService(Context.CLIPBOARD_SERVICE);
        cm.setPrimaryClip(ClipData.newPlainText("N100 Termux commands", value));
        Toast.makeText(this, "Complete command block copied. Paste it into Termux.", Toast.LENGTH_LONG).show();
    }

    private String formatCommandBlock() {
        String rootScript =
            "set -eu\n" +
            "LOG='/data/data/com.termux/files/home/N100-SD-format-log.txt'\n" +
            "exec > \"$LOG\" 2>&1\n" +
            "echo '===== N100 SD FORMAT START ====='\n" +
            "date\n" +
            "id\n" +
            "PART='/dev/block/mmcblk0p1'\n" +
            "echo '=== VERIFY EXACT EXTERNAL SD CARD ==='\n" +
            "cat /sys/dev/block/179:1/uevent\n" +
            "[ \"$(cat /sys/dev/block/179:1/uevent | grep '^DEVNAME=' | cut -d= -f2)\" = 'mmcblk0p1' ] || { echo 'STOP: partition identity mismatch'; exit 21; }\n" +
            "[ \"$(cat /sys/block/mmcblk0/device/type 2>/dev/null)\" = 'SD' ] || { echo 'STOP: mmcblk0 is not identified as an SD card'; exit 22; }\n" +
            "[ \"$(cat /sys/block/mmcblk0/size 2>/dev/null)\" = '65640448' ] || { echo 'STOP: SD disk size does not match the previously identified card'; exit 23; }\n" +
            "[ \"$(cat /sys/dev/block/179:1/size 2>/dev/null)\" = '65640384' ] || { echo 'STOP: SD partition size mismatch'; exit 24; }\n" +
            "sm list-volumes all | grep -q '^public:179,1 .*5B1E-858F$' || { echo 'STOP: Android volume UUID does not match 5B1E-858F'; exit 25; }\n" +
            "echo '=== UNMOUNT EXTERNAL CARD ==='\n" +
            "sm unmount public:179,1\n" +
            "sleep 3\n" +
            "if grep -E '(/dev/block/mmcblk0p1|/mnt/media_rw/5B1E-858F|/storage/5B1E-858F)' /proc/mounts; then echo 'STOP: card is still mounted; nothing was formatted'; exit 26; fi\n" +
            "echo '=== FORMAT THE PARTITION AS FAT32 ==='\n" +
            "if [ -x /system/bin/newfs_msdos ]; then /system/bin/newfs_msdos -F 32 -L N100SD \"$PART\"; elif [ -x /data/data/com.termux/files/usr/bin/mkfs.fat ]; then /data/data/com.termux/files/usr/bin/mkfs.fat -F 32 -n N100SD \"$PART\"; else echo 'STOP: no FAT32 formatter found'; exit 27; fi\n" +
            "echo '=== VERIFY FILESYSTEM AND LABEL ==='\n" +
            "if [ -x /data/data/com.termux/files/usr/bin/blkid ]; then BLKID=/data/data/com.termux/files/usr/bin/blkid; elif [ -x /system/bin/blkid ]; then BLKID=/system/bin/blkid; else echo 'STOP: blkid verification tool missing'; exit 28; fi\n" +
            "TYPE=$(\"$BLKID\" -p -o value -s TYPE \"$PART\" 2>/dev/null || true)\n" +
            "LABEL=$(\"$BLKID\" -p -o value -s LABEL \"$PART\" 2>/dev/null || true)\n" +
            "echo \"Detected TYPE=$TYPE LABEL=$LABEL\"\n" +
            "[ \"$TYPE\" = 'vfat' ] && [ \"$LABEL\" = 'N100SD' ] || { echo 'FORMAT_VERIFIED=NO'; echo 'STOP: FAT32/label verification failed'; exit 29; }\n" +
            "echo '=== REMOUNT CARD THROUGH ANDROID ==='\n" +
            "sm mount public:179,1\n" +
            "sleep 3\n" +
            "sm list-volumes all\n" +
            "echo 'FORMAT_VERIFIED=YES'\n" +
            "echo '===== N100 SD FORMAT COMPLETE ====='\n";

        return "pkg update -y && pkg upgrade -y && pkg install -y coreutils util-linux dosfstools findutils grep\n" +
            "termux-setup-storage\n" +
            "cat > \"$HOME/n100_sd_format_root.sh\" <<'N100_SD_ROOT_SCRIPT'\n" +
            rootScript +
            "N100_SD_ROOT_SCRIPT\n" +
            "chmod 700 \"$HOME/n100_sd_format_root.sh\"\n" +
            "set +e\n" +
            "su -c 'PATH=/data/data/com.termux/files/usr/bin:/system/bin:/system/xbin sh /data/data/com.termux/files/home/n100_sd_format_root.sh'\n" +
            "FORMAT_RC=$?\n" +
            "echo '===== FORMAT LOG ====='\n" +
            "cat \"$HOME/N100-SD-format-log.txt\" 2>/dev/null || true\n" +
            "echo \"Root format script exit code: $FORMAT_RC\"\n";
    }

    private String deleteCommandBlock(String input) {
        String q = shellQuote(input);
        String rootScript =
            "set -eu\n" +
            "LOG='/data/data/com.termux/files/home/N100-SD-delete-log.txt'\n" +
            "exec > \"$LOG\" 2>&1\n" +
            "CARD_UUID='5B1E-858F'\n" +
            "INPUT=" + q + "\n" +
            "sm list-volumes all | grep -q '^public:179,1 .*5B1E-858F$' || { echo 'STOP: expected SD card UUID is not mounted by Android'; exit 41; }\n" +
            "BASE='/mnt/media_rw/5B1E-858F'\n" +
            "if ! grep -Fq ' /mnt/media_rw/5B1E-858F ' /proc/mounts; then BASE='/storage/5B1E-858F'; fi\n" +
            "case \"$INPUT\" in\n" +
            "  /*) TARGET=\"$INPUT\" ;;\n" +
            "  *) TARGET=\"$BASE/$INPUT\" ;;\n" +
            "esac\n" +
            "case \"$TARGET\" in\n" +
            "  /mnt/media_rw/$CARD_UUID/*|/storage/$CARD_UUID/*|/mnt/user/0/$CARD_UUID/*) ;;\n" +
            "  *) echo 'STOP: target is not inside the specified SD card'; exit 42 ;;\n" +
            "esac\n" +
            "[ -d \"$TARGET\" ] || { echo 'STOP: folder does not exist'; exit 43; }\n" +
            "[ ! -L \"$TARGET\" ] || { echo 'STOP: symbolic-link targets are not allowed'; exit 44; }\n" +
            "CANON_TARGET=$(readlink -f \"$TARGET\")\n" +
            "case \"$CANON_TARGET\" in\n" +
            "  /mnt/media_rw/$CARD_UUID/*|/storage/$CARD_UUID/*|/mnt/user/0/$CARD_UUID/*) ;;\n" +
            "  *) echo 'STOP: resolved path escaped the SD card'; exit 45 ;;\n" +
            "esac\n" +
            "case \"$CANON_TARGET\" in\n" +
            "  /mnt/media_rw/$CARD_UUID|/storage/$CARD_UUID|/mnt/user/0/$CARD_UUID) echo 'STOP: card root cannot be deleted'; exit 46 ;;\n" +
            "esac\n" +
            "echo 'ONLY THIS FOLDER WILL BE DELETED:'\n" +
            "printf '%s\\n' \"$CANON_TARGET\"\n" +
            "printf 'Type DELETE to permanently remove this folder and its contents: '\n" +
            "read CONFIRM\n" +
            "[ \"$CONFIRM\" = 'DELETE' ] || { echo 'Cancelled; nothing deleted'; exit 0; }\n" +
            "rm -rf -- \"$CANON_TARGET\"\n" +
            "[ ! -e \"$CANON_TARGET\" ] || { echo 'ERROR: folder still exists'; exit 47; }\n" +
            "echo 'DELETE_VERIFIED=YES'\n";
        return "pkg install -y coreutils util-linux grep\n" +
            "cat > \"$HOME/n100_delete_sd_folder_root.sh\" <<'N100_SD_DELETE_SCRIPT'\n" +
            rootScript +
            "N100_SD_DELETE_SCRIPT\n" +
            "chmod 700 \"$HOME/n100_delete_sd_folder_root.sh\"\n" +
            "set +e\n" +
            "su -c 'PATH=/data/data/com.termux/files/usr/bin:/system/bin:/system/xbin sh /data/data/com.termux/files/home/n100_delete_sd_folder_root.sh'\n" +
            "DELETE_RC=$?\n" +
            "echo '===== FOLDER DELETE LOG ====='\n" +
            "cat \"$HOME/N100-SD-delete-log.txt\" 2>/dev/null || true\n" +
            "echo \"Root delete script exit code: $DELETE_RC\"\n";
    }

    private String shellQuote(String value) {
        return "'" + value.replace("'", "'\\''") + "'";
    }
}
