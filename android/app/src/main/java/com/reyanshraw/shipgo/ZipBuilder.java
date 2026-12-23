package com.reyanshraw.shipgo;

import android.content.Context;
import android.net.Uri;

import androidx.documentfile.provider.DocumentFile;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

/** Packs picked files or a picked folder into one ZIP so the push pipeline has a single input. */
final class ZipBuilder {
    static final long MAX_BYTES = 800L * 1024 * 1024;

    static final class Result {
        File file;
        int files;
        long bytes;
    }

    private ZipBuilder() {}

    static Result build(Context c, List<Uri> files, Uri tree) throws IOException {
        File dir = new File(c.getCacheDir(), "shared");
        if (!dir.isDirectory() && !dir.mkdirs()) throw new IOException("Cannot create cache folder");
        final Result r = new Result();
        r.file = new File(dir, "upload-" + System.currentTimeMillis() + ".zip");
        try (ZipOutputStream z = new ZipOutputStream(new java.io.FileOutputStream(r.file))) {
            Set<String> used = new HashSet<>();
            if (files != null) {
                for (Uri u : files) {
                    String name = unique(used, safeName(ZipExchange.displayName(c, u)));
                    add(c, z, u, name, r);
                }
            }
            if (tree != null) {
                DocumentFile root = DocumentFile.fromTreeUri(c, tree);
                if (root == null || !root.isDirectory()) throw new IOException("Cannot read the chosen folder");
                walk(c, z, root, "", r);
            }
        } catch (IOException e) {
            //noinspection ResultOfMethodCallIgnored
            r.file.delete();
            throw e;
        }
        if (r.files == 0) {
            //noinspection ResultOfMethodCallIgnored
            r.file.delete();
            throw new IOException("Nothing to upload: the selection is empty");
        }
        return r;
    }

    private static void walk(Context c, ZipOutputStream z, DocumentFile dir, String prefix, Result r) throws IOException {
        DocumentFile[] kids = dir.listFiles();
        if (kids.length == 0 && !prefix.isEmpty()) {
            z.putNextEntry(new ZipEntry(prefix)); // keep empty folders
            z.closeEntry();
        }
        for (DocumentFile k : kids) {
            String n = k.getName();
            if (n == null) continue;
            n = safeName(n);
            if (k.isDirectory()) walk(c, z, k, prefix + n + "/", r);
            else if (k.isFile()) add(c, z, k.getUri(), prefix + n, r);
        }
    }

    private static void add(Context c, ZipOutputStream z, Uri uri, String entry, Result r) throws IOException {
        try (InputStream in = c.getContentResolver().openInputStream(uri)) {
            if (in == null) throw new IOException("Cannot read " + entry);
            z.putNextEntry(new ZipEntry(entry));
            byte[] buf = new byte[64 * 1024];
            int n;
            while ((n = in.read(buf)) > 0) {
                z.write(buf, 0, n);
                r.bytes += n;
                if (r.bytes > MAX_BYTES) throw new IOException("Selection is larger than 800 MB");
            }
            z.closeEntry();
            r.files++;
        }
    }

    /** No path separators, no "..", never empty. */
    private static String safeName(String n) {
        String s = n == null ? "" : n.replace('/', '_').replace('\\', '_').trim();
        if (s.isEmpty() || s.equals(".") || s.equals("..")) s = "file";
        return s;
    }

    private static String unique(Set<String> used, String name) {
        String n = name;
        int i = 1;
        while (!used.add(n)) {
            int dot = name.lastIndexOf('.');
            n = dot > 0 ? name.substring(0, dot) + "-" + i + name.substring(dot) : name + "-" + i;
            i++;
        }
        return n;
    }
}
