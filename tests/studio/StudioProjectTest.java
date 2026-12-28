package com.termux.victor.studio;

import java.io.*;
import java.nio.file.*;
import java.util.Comparator;

public final class StudioProjectTest {
    public static void main(String[] args) throws Exception {
        Path root = Files.createTempDirectory("suite").toRealPath();
        try {
            Path folder = Files.createDirectory(root.resolve("sample project"));
            File file = Files.writeString(folder.resolve("code.kt"), "one").toFile();
            StudioProject project = new StudioProject(root.toFile());
            assert project.children(folder.toFile()).length == 1;
            project.save(file, "one", "two");
            assert project.read(file).equals("two");
            try { project.save(file, "one", "three"); throw new AssertionError(); }
            catch (IOException expected) { assert project.read(file).equals("two"); }
            Path link = Files.createSymbolicLink(folder.resolve("link"), file.toPath());
            try { project.read(link.toFile()); throw new AssertionError(); }
            catch (IOException expected) {}
            try { project.checked(root.getParent().toFile()); throw new AssertionError(); }
            catch (IOException expected) {}
            Path bin = Files.createDirectories(root.resolve("usr/bin"));
            Files.createSymbolicLink(bin.resolve("bash"), Path.of("/bin/bash"));
            Files.writeString(folder.resolve("gradlew"), "echo \"$@\"");
            assert project.project(folder.toFile()).equals(folder.toFile());
            Process process = project.start(folder.toFile(), "assembleDebug", root.resolve("usr").toFile());
            assert process.waitFor() == 0;
            assert new String(process.getInputStream().readAllBytes()).trim().equals("--no-daemon --console=plain assembleDebug");
            try { project.start(folder.toFile(), "unexpected", root.toFile()); throw new AssertionError(); }
            catch (IOException expected) {}
            System.out.println("StudioProject checks passed");
        } finally {
            try (var files = Files.walk(root)) {
                files.sorted(Comparator.reverseOrder()).forEach(path -> path.toFile().delete());
            }
        }
    }
}
