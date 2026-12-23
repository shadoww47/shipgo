package com.reyanshraw.shipgo;

import android.content.ContentResolver;
import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.net.Uri;
import android.os.Build;
import android.os.Environment;
import android.provider.MediaStore;
import android.provider.OpenableColumns;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;

/**
 * Termux cannot read this app's private storage, so ZIPs are exchanged through
 * Downloads/ShipGo (Termux sees it as ~/storage/downloads/ShipGo after "Allow storage access").
 */
final class ZipExchange {
    static final String SUBDIR = "ShipGo";

    private ZipExchange() {}

    static String termuxDir() { return TermuxBridge.HOME + "/storage/downloads/" + SUBDIR; }

    static String displayName(Context c, Uri uri) {
        try (Cursor q = c.getContentResolver().query(uri, new String[] {OpenableColumns.DISPLAY_NAME}, null, null, null)) {
            if (q != null && q.moveToFirst()) {
                String n = q.getString(0);
                if (n != null && !n.isEmpty()) return n;
            }
        } catch (Exception ignored) {
        }
        return "project.zip";
    }

    /** Copies the picked ZIP into Downloads/ShipGo and returns the final file name. Blocking: call off the main thread. */
    static String copyToDownloads(Context c, Uri src, String wantedName) throws IOException {
        String name = wantedName.toLowerCase().endsWith(".zip") ? wantedName : wantedName + ".zip";
        ContentResolver cr = c.getContentResolver();
        try (InputStream in = cr.openInputStream(src)) {
            if (in == null) throw new IOException("Cannot open the selected file");
            if (Build.VERSION.SDK_INT >= 29) {
                ContentValues v = new ContentValues();
                v.put(MediaStore.MediaColumns.DISPLAY_NAME, name);
                v.put(MediaStore.MediaColumns.MIME_TYPE, "application/zip");
                v.put(MediaStore.MediaColumns.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS + "/" + SUBDIR);
                Uri dest = cr.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, v);
                if (dest == null) throw new IOException("Cannot create file in Downloads");
                try (OutputStream out = cr.openOutputStream(dest)) {
                    if (out == null) throw new IOException("Cannot write to Downloads");
                    copy(in, out);
                }
                String actual = displayName(c, dest);
                return actual;
            } else {
                File dir = new File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS), SUBDIR);
                if (!dir.isDirectory() && !dir.mkdirs()) throw new IOException("Cannot create " + dir);
                File f = new File(dir, name);
                try (OutputStream out = new FileOutputStream(f)) {
                    copy(in, out);
                }
                return f.getName();
            }
        }
    }

    private static void copy(InputStream in, OutputStream out) throws IOException {
        byte[] buf = new byte[64 * 1024];
        int n;
        while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
    }
}
