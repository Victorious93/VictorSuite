package com.termux.victor.studio;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;

final class StudioProject {
    static final String[] TASKS = {"assembleDebug", "test", "lint", "tasks"};
    private final File home;

    StudioProject(File home) { this.home = home; }

    File checked(File file) throws IOException {
        String base = home.getCanonicalPath();
        String path = file.getCanonicalPath();
        if ((!path.equals(base) && !path.startsWith(base + File.separator))
                || !path.equals(file.getAbsolutePath())) throw new IOException("Outside workspace or linked file");
        return file;
    }

    File[] children(File folder) throws IOException {
        File[] files = checked(folder).listFiles(file -> !file.getName().equals(".git")
                && !file.getName().equals(".gradle") && !file.getName().equals("build"));
        if (files == null) throw new IOException("Cannot list folder");
        Arrays.sort(files, (a,b) -> a.isDirectory() == b.isDirectory() ?
                a.getName().compareToIgnoreCase(b.getName()) : (a.isDirectory() ? -1 : 1));
        return files;
    }

    File create(File folder, String name) throws IOException {
        if (!name.matches("[A-Za-z0-9_][A-Za-z0-9_.-]{0,126}"))
            throw new IOException("Use a simple filename without a path");
        File file = checked(new File(checked(folder), name));
        if (!file.createNewFile()) throw new IOException("File already exists");
        return file;
    }

    String read(File file) throws IOException {
        if (!checked(file).isFile()) throw new IOException("Choose a regular file");
        try (InputStream in = new FileInputStream(file)) { return StudioText.read(in); }
    }

    void save(File file, String original, String text) throws IOException {
        checked(file);
        byte[] data = text.getBytes(StandardCharsets.UTF_8);
        if (data.length > StudioText.LIMIT) throw new IOException("Over 64 KiB. Use Save copy.");
        File temp = File.createTempFile(".vs-edit-", ".tmp", file.getParentFile());
        try {
            try (FileOutputStream out = new FileOutputStream(temp)) {
                out.write(data);
                out.getFD().sync();
            }
            if (!original.equals(read(file))) throw new IOException("Source changed. Use Save copy.");
            if (file.canExecute() && !temp.setExecutable(true)) throw new IOException("Cannot preserve executable");
            if (!temp.renameTo(file)) throw new IOException("Cannot replace source");
        } finally { temp.delete(); }
    }

    File project(File folder) throws IOException {
        while (folder != null) {
            checked(folder);
            if (new File(folder, "gradlew").isFile()) return folder;
            if (folder.equals(home)) break;
            folder = folder.getParentFile();
        }
        throw new IOException("Open a source file under a Gradle wrapper first");
    }

    Process start(File folder, String task, File prefix) throws IOException {
        if (!Arrays.asList(TASKS).contains(task)) throw new IOException("Unknown task");
        checked(new File(folder, "gradlew"));
        File bash = new File(prefix, "bin/bash");
        if (!bash.canExecute()) throw new IOException("Initialize the VictorSuite terminal first");
        ProcessBuilder builder = new ProcessBuilder(bash.getPath(), "./gradlew", "--no-daemon",
                "--console=plain", task).directory(folder).redirectErrorStream(true);
        Map<String,String> env = builder.environment();
        env.put("HOME", home.getPath());
        env.put("PREFIX", prefix.getPath());
        env.put("TMPDIR", new File(prefix, "tmp").getPath());
        env.put("PATH", new File(prefix, "bin").getPath() + ":/system/bin");
        File sdk = new File(home, "android-sdk");
        if (sdk.isDirectory()) env.put("ANDROID_HOME", sdk.getPath());
        return builder.start();
    }
}
