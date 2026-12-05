package studying.build.analyze.report.services;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Map;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;
import org.junit.jupiter.api.Test;

class BuildHeuristicTest {
    private static final String MAIN = """
            public class Main {
                public static void main(String[] args) {}
            }
            """;
    private final BuildHeuristic heuristic = new BuildHeuristic();

    @Test
    void acceptsStandaloneEntryPoint() throws IOException {
        assertTrue(heuristic.inspect("Main.java", MAIN.getBytes(StandardCharsets.UTF_8)).successful());
    }

    @Test
    void rejectsEmptyFileAndSourceWithoutMain() throws IOException {
        assertFalse(heuristic.inspect("Empty.java", new byte[0]).successful());
        assertFalse(heuristic.inspect("Library.java", "class Library {}".getBytes(StandardCharsets.UTF_8)).successful());
    }

    @Test
    void recognizesProjectInAnOuterDirectory() throws IOException {
        assertTrue(heuristic.inspect("project.zip", zip(Map.of(
                "demo/build.gradle.kts", "plugins { java }",
                "demo/src/main/java/sandbox/Main.java", MAIN))).successful());
    }

    @Test
    void rejectsReadmeOnlyAndBuildFilesFromDifferentRoots() throws IOException {
        assertFalse(heuristic.inspect("readme.zip", zip(Map.of("README.md", "Example"))).successful());
        assertFalse(heuristic.inspect("split.zip", zip(Map.of("demo/build.gradle", "plugins { id 'java' }",
                "other/src/main/java/Main.java", MAIN))).successful());
    }

    @Test
    void validatesZipEntriesAfterFindingAProject() throws IOException {
        byte[] archive = zip(Map.of(
                "build.gradle", "plugins { id 'java' }",
                "src/main/java/Main.java", MAIN,
                "../outside.txt", "Example"));
        assertTrue(heuristic.inspect("unsafe.zip", archive).log().getFirst().contains("недопустимый"));
    }

    @Test
    void rejectsTruncatedAndOversizedArchives() throws IOException {
        byte[] archive = zip(Map.of("src/main/java/Main.java", MAIN, "build.gradle.kts", "plugins { java }"));
        assertFalse(heuristic.inspect("truncated.zip", Arrays.copyOf(archive, archive.length - 8)).successful());
        byte[] oversized = zip(Map.of("large.txt", "a".repeat(2 * 1024 * 1024 + 1)));
        assertTrue(heuristic.inspect("large.zip", oversized).log().getFirst().contains("лимит"));
    }

    private byte[] zip(Map<String, String> files) throws IOException {
        var bytes = new ByteArrayOutputStream();
        try (var zip = new ZipOutputStream(bytes, StandardCharsets.UTF_8)) {
            for (var file : files.entrySet()) {
                zip.putNextEntry(new ZipEntry(file.getKey()));
                zip.write(file.getValue().getBytes(StandardCharsets.UTF_8));
                zip.closeEntry();
            }
        }
        return bytes.toByteArray();
    }
}
