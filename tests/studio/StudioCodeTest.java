package com.termux.victor.studio;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;

public final class StudioCodeTest {
    public static void main(String[] args) throws Exception {
        String code = "val counter = \"countFake\\\"\" // countOther\n/* countX */ count";
        List<String> spans = new ArrayList<>();
        StudioCode.scan(code, (a,b,c) -> spans.add(code.substring(a,b)), null);
        assert spans.equals(Arrays.asList("val", "\"countFake\\\"\"", "// countOther", "/* countX */")) : spans;
        assert Arrays.equals(StudioCode.suggest(code, code.length()), new String[]{"counter"});
        assert Arrays.asList(StudioCode.suggest("ret", 3)).contains("return");
        assert StudioCode.suggest("", 0).length == 0;
        assert StudioCode.suggest("123", 3).length == 0;
        assert StudioCode.start("this.name", 9) == 5;
        spans.clear();
        String raw = "\"\"\"a\n// b\"\"\" /* open";
        StudioCode.scan(raw, (a,b,c) -> spans.add(raw.substring(a,b)), null);
        assert spans.size() == 2 && spans.get(1).equals("/* open");
        int[] count = {0};
        StudioCode.scan("val ".repeat(15000), (a,b,c) -> count[0]++, null);
        assert count[0] == 1200;

        Path root = Files.createTempDirectory("vs-source").toRealPath();
        try {
            StudioProject project = new StudioProject(root.toFile());
            Path created = project.create(root.toFile(), "Main.kt").toPath();
            Files.writeString(created, "kept");
            for (String name : new String[]{"Main.kt", "../outside", ".hidden", "a/b", "", "/absolute"}) {
                try { project.create(root.toFile(), name); throw new AssertionError(name); }
                catch (java.io.IOException expected) {}
            }
            assert Files.readString(created).equals("kept");
        } finally {
            Files.deleteIfExists(root.resolve("Main.kt"));
            Files.delete(root);
        }
        System.out.println("StudioCode checks passed");
    }
}
