package com.n100.toolkit;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Bundle;
import android.provider.DocumentsContract;
import android.database.Cursor;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;
import java.io.BufferedReader;
import java.io.File;
import java.io.InputStreamReader;
import java.util.ArrayList;
import java.util.List;

public class SdCardManagerActivity extends Activity {
    private static final String CARD_UUID = "5B1E-858F";
    private static final String VOLUME = "public:179,1";
    private static final String PARTITION = "/dev/block/mmcblk0p1";
    private static final int PICK_TREE = 4101;

    private LinearLayout content;
    private TextView status;
    private Uri treeUri;
    private String rootDocumentId;
    private String currentDocumentId;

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

        heading("SD Card Manager");
        text("External card target: UUID " + CARD_UUID + "\nExpected partition: " + PARTITION + "\nFAT32 label: N100SD");
        text("Formatting erases the entire card. Folder deletion permanently removes the selected folder and its contents. The app verifies the card identity before formatting.");
        status = text("Status: not checked");

        button("CHECK ROOT / TERMUX / SD CARD", v -> checkEnvironment());
        button("COPY TERMUX SETUP COMMANDS", v -> copyCommands(
            "mkdir -p ~/.termux\n" +
            "touch ~/.termux/termux.properties\n" +
            "echo allow-external-apps=true >> ~/.termux/termux.properties\n" +
            "termux-reload-settings\n" +
            "termux-setup-storage\n"));
        button("COPY SD CARD FORMAT SCRIPT FOR TERMUX", v -> copyCommands(
            "cat > ~/n100_sd_format.sh <<'N100_SD_SCRIPT'\n" + formatScript() +
            "N100_SD_SCRIPT\nchmod 700 ~/n100_sd_format.sh\n" +
            "echo Review the script, then run: su -c bash ~/n100_sd_format.sh\n"));
        button("FORMAT EXTERNAL SD CARD — FAT32", v -> confirmFormat());
        button("BROWSE / DELETE SD CARD FOLDERS", v -> chooseCardTree());
        button("RUN FORMAT COMMAND THROUGH TERMUX", v -> confirmTermuxFormat());
        button("BACK", v -> finish());
        checkEnvironment();
    }

    private TextView heading(String value) {
        TextView t = new TextView(this);
        t.setText(value);
        t.setTextSize(24);
        t.setPadding(0, 0, 0, dp(12));
        content.addView(t);
        return t;
    }

    private TextView text(String value) {
        TextView t = new TextView(this);
        t.setText(value);
        t.setTextSize(15);
        t.setPadding(0, dp(5), 0, dp(10));
        content.addView(t);
        return t;
    }

    private void button(String value, View.OnClickListener action) {
        Button b = new Button(this);
        b.setText(value);
        b.setOnClickListener(action);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.bottomMargin = dp(7);
        content.addView(b, lp);
    }

    private void checkEnvironment() {
        String script = "echo ROOT:; id; echo TERMUX_NEWFS:; " +
            "if [ -x /data/data/com.termux/files/usr/bin/newfs_msdos ]; then echo found-in-Termux; " +
            "else echo not-found-in-Termux; fi; echo SYSTEM_NEWFS:; " +
            "if [ -x /system/bin/newfs_msdos ]; then echo /system/bin/newfs_msdos; else echo missing; fi; " +
            "echo SD_TYPE:; cat /sys/block/mmcblk0/device/type 2>/dev/null; " +
            "echo SD_SIZE:; cat /sys/block/mmcblk0/size 2>/dev/null; " +
            "echo VOLUMES:; sm list-volumes all";
        new Thread(() -> {
            String result = runRoot(script);
            runOnUiThread(() -> status.setText("Environment check:\n" + result));
        }).start();
    }

    private String formatScript() {
        return "set -Eeuo pipefail\n" +
            "LOG='/sdcard/Download/N100-SD-format-log.txt'\n" +
            "mkdir -p /sdcard/Download\n" +
            "exec > >(tee -a \"$LOG\") 2>&1\n" +
            "echo '===== N100 SD FORMAT DIAGNOSTIC START ====='\n" +
            "date\n" +
            "echo 'ROOT:'; id\n" +
            "echo '=== STRICT SD CARD IDENTITY CHECK ==='\n" +
            "UEVENT=$(cat /sys/dev/block/179:1/uevent)\n" +
            "echo \"$UEVENT\"\n" +
            "echo \"$UEVENT\" | grep -q 'DEVNAME=mmcblk0p1'\n" +
            "[ \"$(cat /sys/block/mmcblk0/device/type 2>/dev/null)\" = 'SD' ] || { echo 'STOP: disk type is not SD'; exit 21; }\n" +
            "[ \"$(cat /sys/block/mmcblk0/size 2>/dev/null)\" = '65640448' ] || { echo 'STOP: disk size differs from the identified card'; exit 22; }\n" +
            "[ \"$(cat /sys/dev/block/179:1/size 2>/dev/null)\" = '65640384' ] || { echo 'STOP: partition size differs from the identified card'; exit 23; }\n" +
            "sm list-volumes all | grep -q '^public:179,1 .*5B1E-858F$' || { echo 'STOP: Android volume UUID/partition does not match'; exit 24; }\n" +
            "echo '=== UNMOUNT ==='\n" +
            "sm unmount public:179,1\n" +
            "sleep 3\n" +
            "if mount | grep -F 'on /mnt/media_rw/5B1E-858F ' >/dev/null; then echo 'STOP: card remains mounted'; exit 25; fi\n" +
            "echo '=== FORMAT FAT32 ==='\n" +
            "/system/bin/newfs_msdos -F 32 -L N100SD /dev/block/mmcblk0p1\n" +
            "echo '=== VERIFY FILESYSTEM TYPE AND LABEL ==='\n" +
            "TYPE=$(/system/bin/blkid -o value -s TYPE /dev/block/mmcblk0p1 2>/dev/null || true)\n" +
            "LABEL=$(/system/bin/blkid -o value -s LABEL /dev/block/mmcblk0p1 2>/dev/null || true)\n" +
            "echo \"Detected TYPE=$TYPE LABEL=$LABEL\"\n" +
            "[ \"$TYPE\" = 'vfat' ] && [ \"$LABEL\" = 'N100SD' ] || { echo 'FORMAT_VERIFIED=NO'; echo 'ERROR: FAT32 filesystem/label verification failed'; exit 31; }\n" +
            "echo '=== ASK ANDROID TO REMOUNT ==='\n" +
            "sm mount public:179,1 || { echo 'WARNING: Android mount failed after format'; exit 32; }\n" +
            "sleep 3\n" +
            "sm list-volumes all\n" +
            "echo 'FORMAT_VERIFIED=YES'\n" +
            "echo '===== N100 SD FORMAT DIAGNOSTIC END ====='\n";
    }

    private void confirmFormat() {
        EditText input = new EditText(this);
        input.setSingleLine(true);
        input.setHint("Type " + CARD_UUID + " to confirm");
        new AlertDialog.Builder(this)
            .setTitle("Erase external SD card?")
            .setMessage("This formats the identified ~32 GB external SD card as FAT32. All files will be erased. Internal storage is not the target. Type the exact UUID to continue.")
            .setView(input)
            .setNegativeButton("Cancel", null)
            .setPositiveButton("FORMAT", (dialog, which) -> {
                if (!CARD_UUID.equals(input.getText().toString().trim())) {
                    Toast.makeText(this, "UUID did not match. Nothing was formatted.", Toast.LENGTH_LONG).show();
                    return;
                }
                runFormatDirect();
            })
            .show();
    }

    private void runFormatDirect() {
        status.setText("Formatting… root check, identity validation, unmount, FAT32 format, remount.");
        new Thread(() -> {
            String result = runRoot(formatScript());
            result += "\n===== SAVED FORMAT LOG =====\n" + runRoot("cat /sdcard/Download/N100-SD-format-log.txt 2>/dev/null || true");
            runOnUiThread(() -> {
                boolean verified = result.contains("FORMAT_VERIFIED=YES");
                status.setText((verified ? "FORMAT VERIFIED:\n" : "FORMAT NOT VERIFIED — DO NOT ASSUME SUCCESS:\n") + result + "\nFull output: /sdcard/Download/N100-SD-format-log.txt");
                ToolkitApplication.logEvent(this, verified ? "SD format verified by filesystem type and label." : "SD format NOT verified. Output: " + result);
                Toast.makeText(this, verified ? "FAT32 format verified." : "Format not verified. Check diagnostic log.", Toast.LENGTH_LONG).show();
            });
        }).start();
    }

    private void confirmTermuxFormat() {
        EditText input = new EditText(this);
        input.setSingleLine(true);
        input.setHint("Type " + CARD_UUID + " to confirm");
        new AlertDialog.Builder(this)
            .setTitle("Run format through Termux?")
            .setMessage("This sends the same strict-check FAT32 format script to Termux using its RUN_COMMAND interface. Termux must be installed, allow external apps, and this app must have Termux's Run Commands permission.")
            .setView(input)
            .setNegativeButton("Cancel", null)
            .setPositiveButton("RUN IN TERMUX", (dialog, which) -> {
                if (!CARD_UUID.equals(input.getText().toString().trim())) {
                    Toast.makeText(this, "UUID did not match. Nothing was sent.", Toast.LENGTH_LONG).show();
                    return;
                }
                launchTermux(formatScript());
            })
            .show();
    }

    private void launchTermux(String script) {
        try {
            Intent intent = new Intent();
            intent.setClassName("com.termux", "com.termux.app.RunCommandService");
            intent.setAction("com.termux.RUN_COMMAND");
            intent.putExtra("com.termux.RUN_COMMAND_PATH", "/data/data/com.termux/files/usr/bin/bash");
            intent.putExtra("com.termux.RUN_COMMAND_ARGUMENTS", new String[]{"-lc", "su -c " + shellQuote(script)});
            intent.putExtra("com.termux.RUN_COMMAND_WORKDIR", "/data/data/com.termux/files/home");
            intent.putExtra("com.termux.RUN_COMMAND_BACKGROUND", false);
            intent.putExtra("com.termux.RUN_COMMAND_SESSION_ACTION", "0");
            startService(intent);
            ToolkitApplication.logEvent(this, "Termux RUN_COMMAND service started for SD format script.");
            Toast.makeText(this, "Termux command started. Check diagnostic output before assuming success.", Toast.LENGTH_LONG).show();
        } catch (Exception e) {
            ToolkitApplication.logEvent(this, "Termux RUN_COMMAND failed to start; permission or service error.", e);
            new AlertDialog.Builder(this).setTitle("Termux command failed to start")
                .setMessage(e.toString() + "\nOpen Android Settings > Apps > N100 Ultimate Toolkit > Permissions and grant Termux Run Commands if available. In Termux, set allow-external-apps=true in ~/.termux/termux.properties, then run termux-reload-settings.")
                .setPositiveButton("OK", null).show();
        }
    }

    private void copyCommands(String value) {
        android.content.ClipboardManager cm = (android.content.ClipboardManager)getSystemService(CLIPBOARD_SERVICE);
        cm.setPrimaryClip(android.content.ClipData.newPlainText("N100 SD commands", value));
        Toast.makeText(this, "Commands copied. Paste into Termux.", Toast.LENGTH_LONG).show();
    }

    private String shellQuote(String value) {
        return "'" + value.replace("'", "'\\''") + "'";
    }

    private void chooseCardTree() {
        Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT_TREE);
        intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION |
            Intent.FLAG_GRANT_WRITE_URI_PERMISSION |
            Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION);
        intent.putExtra(DocumentsContract.EXTRA_INITIAL_URI,
            Uri.parse("content://com.android.externalstorage.documents/tree/5B1E-858F%3A"));
        startActivityForResult(intent, PICK_TREE);
    }

    @Override protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == PICK_TREE && resultCode == RESULT_OK && data != null && data.getData() != null) {
            treeUri = data.getData();
            try {
                getContentResolver().takePersistableUriPermission(treeUri,
                    data.getFlags() & (Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_GRANT_WRITE_URI_PERMISSION));
                rootDocumentId = DocumentsContract.getTreeDocumentId(treeUri);
                currentDocumentId = rootDocumentId;
                showFolderList();
            } catch (Exception e) {
                status.setText("Folder access failed: " + e);
            }
        }
    }

    private void showFolderList() {
        content.removeAllViews();
        heading("SD Card Folder Manager");
        text("Granted tree: " + treeUri + "\nCurrent folder: " + currentDocumentId);
        button("UP ONE LEVEL", v -> {
            if (currentDocumentId != null && !currentDocumentId.equals(rootDocumentId)) {
                int slash = currentDocumentId.lastIndexOf('/');
                currentDocumentId = slash >= 0 ? currentDocumentId.substring(0, slash) : rootDocumentId;
                if (currentDocumentId.length() < rootDocumentId.length()) currentDocumentId = rootDocumentId;
                showFolderList();
            }
        });
        button("DELETE THIS FOLDER (NOT CARD ROOT)", v -> {
            if (currentDocumentId.equals(rootDocumentId)) {
                Toast.makeText(this, "The SD card root cannot be deleted.", Toast.LENGTH_SHORT).show();
            } else confirmDelete(currentDocumentId, displayName(currentDocumentId));
        });
        button("REFRESH FOLDERS", v -> showFolderList());
        button("CLOSE FOLDER MANAGER", v -> finish());

        List<FolderEntry> folders = listFolders(currentDocumentId);
        if (folders.isEmpty()) text("No child folders found in this directory.");
        for (FolderEntry folder : folders) {
            button("OPEN: " + folder.name, v -> {
                currentDocumentId = folder.documentId;
                showFolderList();
            });
            button("DELETE: " + folder.name, v -> confirmDelete(folder.documentId, folder.name));
        }
    }

    private static class FolderEntry {
        String name;
        String documentId;
        FolderEntry(String name, String id) { this.name = name; this.documentId = id; }
    }

    private List<FolderEntry> listFolders(String parentId) {
        List<FolderEntry> result = new ArrayList<>();
        Cursor cursor = null;
        try {
            Uri children = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, parentId);
            cursor = getContentResolver().query(children,
                new String[]{DocumentsContract.Document.COLUMN_DOCUMENT_ID,
                    DocumentsContract.Document.COLUMN_DISPLAY_NAME,
                    DocumentsContract.Document.COLUMN_MIME_TYPE}, null, null, null);
            if (cursor != null) while (cursor.moveToNext()) {
                String id = cursor.getString(0);
                String name = cursor.getString(1);
                String mime = cursor.getString(2);
                if (DocumentsContract.Document.MIME_TYPE_DIR.equals(mime)) result.add(new FolderEntry(name, id));
            }
        } catch (Exception e) {
            status.setText("Folder listing error: " + e);
        } finally { if (cursor != null) cursor.close(); }
        return result;
    }

    private String displayName(String documentId) {
        int slash = documentId.lastIndexOf('/');
        String name = slash >= 0 ? documentId.substring(slash + 1) : documentId;
        int colon = name.lastIndexOf(':');
        return colon >= 0 ? name.substring(colon + 1) : name;
    }

    private void confirmDelete(String documentId, String name) {
        if (documentId.equals(rootDocumentId)) {
            Toast.makeText(this, "The SD card root cannot be deleted.", Toast.LENGTH_SHORT).show();
            return;
        }
        new AlertDialog.Builder(this)
            .setTitle("Delete folder?")
            .setMessage("Permanently delete '" + name + "' and all files/folders inside it?")
            .setNegativeButton("Cancel", null)
            .setPositiveButton("DELETE", (dialog, which) -> {
                status.setText("Deleting " + name + "…");
                new Thread(() -> {
                    String result;
                    try {
                        Uri doc = DocumentsContract.buildDocumentUriUsingTree(treeUri, documentId);
                        deleteRecursively(doc);
                        result = "Deleted folder: " + name;
                    } catch (Exception e) { result = "Delete failed: " + e; }
                    final String message = result;
                    runOnUiThread(() -> {
                        status.setText(message);
                        showFolderList();
                        Toast.makeText(this, message, Toast.LENGTH_LONG).show();
                    });
                }).start();
            }).show();
    }

    private void deleteRecursively(Uri documentUri) throws Exception {
        String docId = DocumentsContract.getDocumentId(documentUri);
        Uri childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, docId);
        Cursor cursor = getContentResolver().query(childrenUri,
            new String[]{DocumentsContract.Document.COLUMN_DOCUMENT_ID,
                DocumentsContract.Document.COLUMN_MIME_TYPE}, null, null, null);
        List<Uri> children = new ArrayList<>();
        if (cursor != null) {
            while (cursor.moveToNext()) {
                String childId = cursor.getString(0);
                children.add(DocumentsContract.buildDocumentUriUsingTree(treeUri, childId));
            }
            cursor.close();
        }
        for (Uri child : children) deleteRecursively(child);
        if (!DocumentsContract.deleteDocument(getContentResolver(), documentUri)) {
            throw new Exception("Provider refused delete: " + documentUri);
        }
    }

    private String runRoot(String script) {
        Process process = null;
        try {
            process = new ProcessBuilder("su", "-c", script).redirectErrorStream(true).start();
            BufferedReader reader = new BufferedReader(new InputStreamReader(process.getInputStream()));
            StringBuilder output = new StringBuilder();
            String line;
            while ((line = reader.readLine()) != null) output.append(line).append('\n');
            int exit = process.waitFor();
            output.append("Exit code: ").append(exit);
            return output.toString();
        } catch (Exception e) {
            ToolkitApplication.logEvent(this, "Root command execution failed.", e);
            return "Root command error: " + e;
        } finally { if (process != null) process.destroy(); }
    }
} ~/.termux/termux.properties || echo allow-external-apps=true >> ~/.termux/termux.properties\ntermux-reload-settings\ntermux-setup-storage\n"));
        button("COPY SD CARD FORMAT SCRIPT FOR TERMUX", v -> copyCommands("cat > ~/n100_sd_format.sh <<'N100_SD_SCRIPT'\n" + formatScript() + "N100_SD_SCRIPT\nchmod 700 ~/n100_sd_format.sh\necho 'Review the script, then run: su -c bash ~/n100_sd_format.sh'\n"));
        button("FORMAT EXTERNAL SD CARD — FAT32", v -> confirmFormat());
        button("BROWSE / DELETE SD CARD FOLDERS", v -> chooseCardTree());
        button("RUN FORMAT COMMAND THROUGH TERMUX", v -> confirmTermuxFormat());
        button("BACK", v -> finish());
        checkEnvironment();
    }

    private TextView heading(String value) {
        TextView t = new TextView(this);
        t.setText(value);
        t.setTextSize(24);
        t.setPadding(0, 0, 0, dp(12));
        content.addView(t);
        return t;
    }

    private TextView text(String value) {
        TextView t = new TextView(this);
        t.setText(value);
        t.setTextSize(15);
        t.setPadding(0, dp(5), 0, dp(10));
        content.addView(t);
        return t;
    }

    private void button(String value, View.OnClickListener action) {
        Button b = new Button(this);
        b.setText(value);
        b.setOnClickListener(action);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.bottomMargin = dp(7);
        content.addView(b, lp);
    }

    private void checkEnvironment() {
        String script = "echo ROOT:; id; echo TERMUX_NEWFS:; " +
            "if [ -x /data/data/com.termux/files/usr/bin/newfs_msdos ]; then echo found-in-Termux; " +
            "else echo not-found-in-Termux; fi; echo SYSTEM_NEWFS:; " +
            "if [ -x /system/bin/newfs_msdos ]; then echo /system/bin/newfs_msdos; else echo missing; fi; " +
            "echo SD_TYPE:; cat /sys/block/mmcblk0/device/type 2>/dev/null; " +
            "echo SD_SIZE:; cat /sys/block/mmcblk0/size 2>/dev/null; " +
            "echo VOLUMES:; sm list-volumes all";
        new Thread(() -> {
            String result = runRoot(script);
            runOnUiThread(() -> status.setText("Environment check:\n" + result));
        }).start();
    }

    private String formatScript() {
        return "set -Eeuo pipefail\n" +
            "LOG='/sdcard/Download/N100-SD-format-log.txt'\n" +
            "mkdir -p /sdcard/Download\n" +
            "exec > >(tee -a \"$LOG\") 2>&1\n" +
            "echo '===== N100 SD FORMAT DIAGNOSTIC START ====='\n" +
            "date\n" +
            "echo 'ROOT:'; id\n" +
            "echo '=== STRICT SD CARD IDENTITY CHECK ==='\n" +
            "UEVENT=$(cat /sys/dev/block/179:1/uevent)\n" +
            "echo \"$UEVENT\"\n" +
            "echo \"$UEVENT\" | grep -q 'DEVNAME=mmcblk0p1'\n" +
            "[ \"$(cat /sys/block/mmcblk0/device/type 2>/dev/null)\" = 'SD' ] || { echo 'STOP: disk type is not SD'; exit 21; }\n" +
            "[ \"$(cat /sys/block/mmcblk0/size 2>/dev/null)\" = '65640448' ] || { echo 'STOP: disk size differs from the identified card'; exit 22; }\n" +
            "[ \"$(cat /sys/dev/block/179:1/size 2>/dev/null)\" = '65640384' ] || { echo 'STOP: partition size differs from the identified card'; exit 23; }\n" +
            "sm list-volumes all | grep -q '^public:179,1 .*5B1E-858F$' || { echo 'STOP: Android volume UUID/partition does not match'; exit 24; }\n" +
            "echo '=== UNMOUNT ==='\n" +
            "sm unmount public:179,1\n" +
            "sleep 3\n" +
            "if mount | grep -F 'on /mnt/media_rw/5B1E-858F ' >/dev/null; then echo 'STOP: card remains mounted'; exit 25; fi\n" +
            "echo '=== FORMAT FAT32 ==='\n" +
            "/system/bin/newfs_msdos -F 32 -L N100SD /dev/block/mmcblk0p1\n" +
            "echo '=== VERIFY FILESYSTEM TYPE AND LABEL ==='\n" +
            "TYPE=$(/system/bin/blkid -o value -s TYPE /dev/block/mmcblk0p1 2>/dev/null || true)\n" +
            "LABEL=$(/system/bin/blkid -o value -s LABEL /dev/block/mmcblk0p1 2>/dev/null || true)\n" +
            "echo \"Detected TYPE=$TYPE LABEL=$LABEL\"\n" +
            "[ \"$TYPE\" = 'vfat' ] && [ \"$LABEL\" = 'N100SD' ] || { echo 'FORMAT_VERIFIED=NO'; echo 'ERROR: FAT32 filesystem/label verification failed'; exit 31; }\n" +
            "echo '=== ASK ANDROID TO REMOUNT ==='\n" +
            "sm mount public:179,1 || { echo 'WARNING: Android mount failed after format'; exit 32; }\n" +
            "sleep 3\n" +
            "sm list-volumes all\n" +
            "echo 'FORMAT_VERIFIED=YES'\n" +
            "echo '===== N100 SD FORMAT DIAGNOSTIC END ====='\n";
    }

    private void confirmFormat() {
        EditText input = new EditText(this);
        input.setSingleLine(true);
        input.setHint("Type " + CARD_UUID + " to confirm");
        new AlertDialog.Builder(this)
            .setTitle("Erase external SD card?")
            .setMessage("This formats the identified ~32 GB external SD card as FAT32. All files will be erased. Internal storage is not the target. Type the exact UUID to continue.")
            .setView(input)
            .setNegativeButton("Cancel", null)
            .setPositiveButton("FORMAT", (dialog, which) -> {
                if (!CARD_UUID.equals(input.getText().toString().trim())) {
                    Toast.makeText(this, "UUID did not match. Nothing was formatted.", Toast.LENGTH_LONG).show();
                    return;
                }
                runFormatDirect();
            })
            .show();
    }

    private void runFormatDirect() {
        status.setText("Formatting… root check, identity validation, unmount, FAT32 format, remount.");
        new Thread(() -> {
            String result = runRoot(formatScript());
            runOnUiThread(() -> {
                status.setText("Format result:\n" + result);
                Toast.makeText(this, "Format command completed. Review the result.", Toast.LENGTH_LONG).show();
            });
        }).start();
    }

    private void confirmTermuxFormat() {
        EditText input = new EditText(this);
        input.setSingleLine(true);
        input.setHint("Type " + CARD_UUID + " to confirm");
        new AlertDialog.Builder(this)
            .setTitle("Run format through Termux?")
            .setMessage("This sends the same strict-check FAT32 format script to Termux using its RUN_COMMAND interface. Termux must be installed, allow external apps, and this app must have Termux's Run Commands permission.")
            .setView(input)
            .setNegativeButton("Cancel", null)
            .setPositiveButton("RUN IN TERMUX", (dialog, which) -> {
                if (!CARD_UUID.equals(input.getText().toString().trim())) {
                    Toast.makeText(this, "UUID did not match. Nothing was sent.", Toast.LENGTH_LONG).show();
                    return;
                }
                launchTermux(formatScript());
            })
            .show();
    }

    private void launchTermux(String script) {
        try {
            Intent intent = new Intent();
            intent.setClassName("com.termux", "com.termux.app.RunCommandService");
            intent.setAction("com.termux.RUN_COMMAND");
            intent.putExtra("com.termux.RUN_COMMAND_PATH", "/data/data/com.termux/files/usr/bin/bash");
            intent.putExtra("com.termux.RUN_COMMAND_ARGUMENTS", new String[]{"-lc", "su -c " + shellQuote(script)});
            intent.putExtra("com.termux.RUN_COMMAND_WORKDIR", "/data/data/com.termux/files/home");
            intent.putExtra("com.termux.RUN_COMMAND_BACKGROUND", false);
            intent.putExtra("com.termux.RUN_COMMAND_SESSION_ACTION", "0");
            startService(intent);
            Toast.makeText(this, "Command sent to Termux. Review its terminal output.", Toast.LENGTH_LONG).show();
        } catch (Exception e) {
            new AlertDialog.Builder(this).setTitle("Termux command failed to start")
                .setMessage(e.toString() + "\nCheck Termux installation, Run Commands permission, and allow-external-apps=true.")
                .setPositiveButton("OK", null).show();
        }
    }

    private String shellQuote(String value) {
        return "'" + value.replace("'", "'\\''") + "'";
    }

    private void chooseCardTree() {
        Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT_TREE);
        intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION |
            Intent.FLAG_GRANT_WRITE_URI_PERMISSION |
            Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION);
        intent.putExtra(DocumentsContract.EXTRA_INITIAL_URI,
            Uri.parse("content://com.android.externalstorage.documents/tree/5B1E-858F%3A"));
        startActivityForResult(intent, PICK_TREE);
    }

    @Override protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == PICK_TREE && resultCode == RESULT_OK && data != null && data.getData() != null) {
            treeUri = data.getData();
            try {
                getContentResolver().takePersistableUriPermission(treeUri,
                    data.getFlags() & (Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_GRANT_WRITE_URI_PERMISSION));
                rootDocumentId = DocumentsContract.getTreeDocumentId(treeUri);
                currentDocumentId = rootDocumentId;
                showFolderList();
            } catch (Exception e) {
                status.setText("Folder access failed: " + e);
            }
        }
    }

    private void showFolderList() {
        content.removeAllViews();
        heading("SD Card Folder Manager");
        text("Granted tree: " + treeUri + "\nCurrent folder: " + currentDocumentId);
        button("UP ONE LEVEL", v -> {
            if (currentDocumentId != null && !currentDocumentId.equals(rootDocumentId)) {
                int slash = currentDocumentId.lastIndexOf('/');
                currentDocumentId = slash >= 0 ? currentDocumentId.substring(0, slash) : rootDocumentId;
                if (currentDocumentId.length() < rootDocumentId.length()) currentDocumentId = rootDocumentId;
                showFolderList();
            }
        });
        button("DELETE THIS FOLDER (NOT CARD ROOT)", v -> {
            if (currentDocumentId.equals(rootDocumentId)) {
                Toast.makeText(this, "The SD card root cannot be deleted.", Toast.LENGTH_SHORT).show();
            } else confirmDelete(currentDocumentId, displayName(currentDocumentId));
        });
        button("REFRESH FOLDERS", v -> showFolderList());
        button("CLOSE FOLDER MANAGER", v -> finish());

        List<FolderEntry> folders = listFolders(currentDocumentId);
        if (folders.isEmpty()) text("No child folders found in this directory.");
        for (FolderEntry folder : folders) {
            button("OPEN: " + folder.name, v -> {
                currentDocumentId = folder.documentId;
                showFolderList();
            });
            button("DELETE: " + folder.name, v -> confirmDelete(folder.documentId, folder.name));
        }
    }

    private static class FolderEntry {
        String name;
        String documentId;
        FolderEntry(String name, String id) { this.name = name; this.documentId = id; }
    }

    private List<FolderEntry> listFolders(String parentId) {
        List<FolderEntry> result = new ArrayList<>();
        Cursor cursor = null;
        try {
            Uri children = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, parentId);
            cursor = getContentResolver().query(children,
                new String[]{DocumentsContract.Document.COLUMN_DOCUMENT_ID,
                    DocumentsContract.Document.COLUMN_DISPLAY_NAME,
                    DocumentsContract.Document.COLUMN_MIME_TYPE}, null, null, null);
            if (cursor != null) while (cursor.moveToNext()) {
                String id = cursor.getString(0);
                String name = cursor.getString(1);
                String mime = cursor.getString(2);
                if (DocumentsContract.Document.MIME_TYPE_DIR.equals(mime)) result.add(new FolderEntry(name, id));
            }
        } catch (Exception e) {
            status.setText("Folder listing error: " + e);
        } finally { if (cursor != null) cursor.close(); }
        return result;
    }

    private String displayName(String documentId) {
        int slash = documentId.lastIndexOf('/');
        String name = slash >= 0 ? documentId.substring(slash + 1) : documentId;
        int colon = name.lastIndexOf(':');
        return colon >= 0 ? name.substring(colon + 1) : name;
    }

    private void confirmDelete(String documentId, String name) {
        if (documentId.equals(rootDocumentId)) {
            Toast.makeText(this, "The SD card root cannot be deleted.", Toast.LENGTH_SHORT).show();
            return;
        }
        new AlertDialog.Builder(this)
            .setTitle("Delete folder?")
            .setMessage("Permanently delete '" + name + "' and all files/folders inside it?")
            .setNegativeButton("Cancel", null)
            .setPositiveButton("DELETE", (dialog, which) -> {
                status.setText("Deleting " + name + "…");
                new Thread(() -> {
                    String result;
                    try {
                        Uri doc = DocumentsContract.buildDocumentUriUsingTree(treeUri, documentId);
                        deleteRecursively(doc);
                        result = "Deleted folder: " + name;
                    } catch (Exception e) { result = "Delete failed: " + e; }
                    final String message = result;
                    runOnUiThread(() -> {
                        status.setText(message);
                        showFolderList();
                        Toast.makeText(this, message, Toast.LENGTH_LONG).show();
                    });
                }).start();
            }).show();
    }

    private void deleteRecursively(Uri documentUri) throws Exception {
        String docId = DocumentsContract.getDocumentId(documentUri);
        Uri childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, docId);
        Cursor cursor = getContentResolver().query(childrenUri,
            new String[]{DocumentsContract.Document.COLUMN_DOCUMENT_ID,
                DocumentsContract.Document.COLUMN_MIME_TYPE}, null, null, null);
        List<Uri> children = new ArrayList<>();
        if (cursor != null) {
            while (cursor.moveToNext()) {
                String childId = cursor.getString(0);
                children.add(DocumentsContract.buildDocumentUriUsingTree(treeUri, childId));
            }
            cursor.close();
        }
        for (Uri child : children) deleteRecursively(child);
        if (!DocumentsContract.deleteDocument(getContentResolver(), documentUri)) {
            throw new Exception("Provider refused delete: " + documentUri);
        }
    }

    private String runRoot(String script) {
        Process process = null;
        try {
            process = new ProcessBuilder("su", "-c", script).redirectErrorStream(true).start();
            BufferedReader reader = new BufferedReader(new InputStreamReader(process.getInputStream()));
            StringBuilder output = new StringBuilder();
            String line;
            while ((line = reader.readLine()) != null) output.append(line).append('\n');
            int exit = process.waitFor();
            output.append("Exit code: ").append(exit);
            return output.toString();
        } catch (Exception e) {
            return "Root command error: " + e;
        } finally { if (process != null) process.destroy(); }
    }
}