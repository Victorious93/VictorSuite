package com.termux.victor.studio;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.Set;
import java.util.stream.Collectors;

import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

/**
 * JVM checks for the IDE's file and task safety rules (no Android, no process is started): paths stay inside the
 * workspace and are never links, new files take one plain name and never replace anything, saves refuse a source that
 * changed, and only the fixed Gradle tasks can start. Fictional files only. Test only; no source change.
 */
public class StudioProjectTest {
    @Rule public TemporaryFolder tmp = new TemporaryFolder();
    private File root;
    private File home;
    private StudioProject project;

    @Before public void setUp() throws IOException {
        root = tmp.getRoot().getCanonicalFile();
        home = new File(root, "ws");
        assertTrue(home.mkdir());
        project = new StudioProject(home);
    }

    private File write(File file, String text) throws IOException {
        Files.write(file.toPath(), text.getBytes(StandardCharsets.UTF_8));
        return file;
    }

    private static String message(IOException e) { return String.valueOf(e.getMessage()); }

    @Test public void pathsOutsideTheWorkspaceAreRefused() throws IOException {
        File inside = write(new File(home, "a.txt"), "x");
        assertEquals(inside, project.checked(inside));
        assertEquals(home, project.checked(home));
        File sibling = new File(root, "ws2");  // shares the "ws" prefix but is another folder
        assertTrue(sibling.mkdir());
        assertThrows(IOException.class, () -> project.checked(sibling));
        assertThrows(IOException.class, () -> project.checked(new File(sibling, "a.txt")));
        assertThrows(IOException.class, () -> project.checked(new File(home, "../ws2/a.txt")));
        assertThrows(IOException.class, () -> project.checked(root));
    }

    @Test public void linksAreRefusedWhetherTheyPointOutsideOrInside() throws IOException {
        File outside = write(new File(root, "secret.txt"), "private");
        File real = write(new File(home, "real.txt"), "ok");
        Path out = home.toPath().resolve("out.txt");
        Path in = home.toPath().resolve("in.txt");
        Files.createSymbolicLink(out, outside.toPath());
        Files.createSymbolicLink(in, real.toPath());
        assertThrows(IOException.class, () -> project.checked(out.toFile()));
        assertThrows(IOException.class, () -> project.checked(in.toFile()));
        assertThrows(IOException.class, () -> project.read(out.toFile()));
        File linkedDir = new File(home, "linked");
        Files.createSymbolicLink(linkedDir.toPath(), root.toPath());
        assertThrows(IOException.class, () -> project.children(linkedDir));
        assertThrows(IOException.class, () -> project.create(linkedDir, "x.txt"));
    }

    @Test public void listingSortsFoldersFirstAndHidesBuildFolders() throws IOException {
        assertTrue(new File(home, "src").mkdir());
        assertTrue(new File(home, "Docs").mkdir());
        assertTrue(new File(home, ".git").mkdir());
        assertTrue(new File(home, ".gradle").mkdir());
        assertTrue(new File(home, "build").mkdir());
        write(new File(home, "b.txt"), "");
        write(new File(home, "A.txt"), "");
        String[] names = Arrays.stream(project.children(home)).map(File::getName).toArray(String[]::new);
        assertArrayEquals(new String[] {"Docs", "src", "A.txt", "b.txt"}, names);
        assertThrows(IOException.class, () -> project.children(root));
    }

    @Test public void newFilesTakeOnePlainNameAndNeverReplaceAnything() throws IOException {
        File made = project.create(home, "Main_1.kt");
        assertTrue(made.isFile());
        assertEquals(0, made.length());
        String max = "a".repeat(127);
        assertTrue(project.create(home, max).isFile());
        String[] bad = {"", ".hidden", "-dash", "a/b", "..", "a\\b", "a b", "a\u0000b", "é.txt", "a".repeat(128), "dir/../x"};
        for (String name : bad) {
            assertThrows("name '" + name + "' must be refused", IOException.class, () -> project.create(home, name));
        }
        write(made, "keep me");
        IOException again = assertThrows(IOException.class, () -> project.create(home, "Main_1.kt"));
        assertEquals("File already exists", message(again));
        assertEquals("keep me", new String(Files.readAllBytes(made.toPath()), StandardCharsets.UTF_8));
        assertThrows(IOException.class, () -> project.create(root, "outside.txt"));
        assertFalse(new File(root, "outside.txt").exists());
    }

    @Test public void readRefusesFoldersBinaryOversizedAndBadText() throws IOException {
        assertEquals("héllo\n", project.read(write(new File(home, "ok.txt"), "héllo\n")));
        assertThrows(IOException.class, () -> project.read(home));
        File binary = new File(home, "bin.dat");
        Files.write(binary.toPath(), new byte[] {'a', 0, 'b'});
        assertEquals("Binary file", message(assertThrows(IOException.class, () -> project.read(binary))));
        File big = new File(home, "big.txt");
        Files.write(big.toPath(), new byte[StudioText.LIMIT + 1]);
        assertEquals("File too large", message(assertThrows(IOException.class, () -> project.read(big))));
        File exact = new File(home, "exact.txt");
        Files.write(exact.toPath(), "a".repeat(StudioText.LIMIT).getBytes(StandardCharsets.UTF_8));
        assertEquals(StudioText.LIMIT, project.read(exact).length());
        File badUtf8 = new File(home, "bad.txt");
        Files.write(badUtf8.toPath(), new byte[] {(byte) 0xC3, (byte) 0x28});
        assertThrows(IOException.class, () -> project.read(badUtf8));
    }

    @Test public void saveReplacesOnlyAnUnchangedSourceAndLeavesNoTempFile() throws IOException {
        File file = write(new File(home, "App.kt"), "one");
        project.save(file, "one", "two\n");
        assertEquals("two\n", project.read(file));
        IOException changed = assertThrows(IOException.class, () -> project.save(file, "one", "three"));
        assertEquals("Source changed. Use Save copy.", message(changed));
        assertEquals("two\n", project.read(file));
        IOException tooBig = assertThrows(IOException.class, () -> project.save(file, "two\n", "a".repeat(StudioText.LIMIT + 1)));
        assertEquals("Over 64 KiB. Use Save copy.", message(tooBig));
        assertEquals("two\n", project.read(file));
        project.save(file, "two\n", "a".repeat(StudioText.LIMIT));
        assertEquals(StudioText.LIMIT, project.read(file).length());
        Set<String> left = Arrays.stream(home.list()).collect(Collectors.toSet());
        assertEquals(Set.of("App.kt"), left);
        File outside = write(new File(root, "o.txt"), "x");
        assertThrows(IOException.class, () -> project.save(outside, "x", "y"));
        assertEquals("x", new String(Files.readAllBytes(outside.toPath()), StandardCharsets.UTF_8));
    }

    @Test public void saveKeepsAnExecutableFileExecutable() throws IOException {
        File script = write(new File(home, "run.sh"), "echo a\n");
        assertTrue(script.setExecutable(true));
        project.save(script, "echo a\n", "echo b\n");
        assertTrue(script.canExecute());
        assertEquals("echo b\n", project.read(script));
    }

    @Test public void projectRootIsTheNearestGradleWrapperInsideTheWorkspace() throws IOException {
        File app = new File(home, "demo/app/src");
        assertTrue(app.mkdirs());
        assertThrows(IOException.class, () -> project.project(app));  // no wrapper yet
        File demo = new File(home, "demo");
        write(new File(demo, "gradlew"), "#!/bin/sh\n");
        assertEquals(demo, project.project(app));
        write(new File(demo, "app/gradlew"), "#!/bin/sh\n");
        assertEquals(new File(demo, "app"), project.project(app));  // nearest wins
        write(new File(root, "gradlew"), "#!/bin/sh\n");  // a wrapper above the workspace is never used
        File bare = new File(home, "bare");
        assertTrue(bare.mkdir());
        assertThrows(IOException.class, () -> project.project(bare));
        assertThrows(IOException.class, () -> project.project(root));
    }

    @Test public void onlyTheFixedTasksStartAndNothingStartsWithoutThePrefixShell() throws IOException {
        assertArrayEquals(new String[] {"assembleDebug", "test", "lint", "tasks"}, StudioProject.TASKS);
        File folder = new File(home, "demo");
        assertTrue(folder.mkdir());
        File prefix = new File(root, "usr");
        assertTrue(prefix.mkdir());
        for (String task : new String[] {"clean", "assemble", "test --info", "tasks;id", "", "TEST", "--version"}) {
            IOException refused = assertThrows("task '" + task + "' must be refused", IOException.class, () -> project.start(folder, task, prefix));
            assertEquals("Unknown task", message(refused));
        }
        IOException noShell = assertThrows(IOException.class, () -> project.start(folder, "test", prefix));
        assertEquals("Initialize the VictorSuite terminal first", message(noShell));
        assertThrows(IOException.class, () -> project.start(root, "test", prefix));  // folder outside the workspace
    }
}
