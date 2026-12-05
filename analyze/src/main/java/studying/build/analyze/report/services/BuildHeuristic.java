package studying.build.analyze.report.services;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.zip.CRC32;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;
import org.springframework.stereotype.Component;
import studying.build.analyze.report.model.AnalysisOutcome;

@Component
public class BuildHeuristic {
    private static final int MAX_ENTRIES = 500;
    private static final int MAX_ENTRY_BYTES = 2 * 1024 * 1024;
    private static final int MAX_INFLATED_BYTES = 20 * 1024 * 1024;
    private static final Pattern TYPE = Pattern.compile("\\b(?:class|interface|enum|record)[ \\t]+\\p{javaJavaIdentifierStart}\\p{javaJavaIdentifierPart}*");
    private static final Pattern MAIN = Pattern.compile(
            "\\bpublic\\s+static\\s+void\\s+main\\s*\\(\\s*String\\s*(?:\\[\\s*]|\\.\\.\\.)\\s*\\p{javaJavaIdentifierStart}\\p{javaJavaIdentifierPart}*\\s*\\)");
    private static final Pattern PROJECT_SOURCE = Pattern.compile("((?:[^/]+/)?)(?:src/main/java/).+\\.java");
    private static final Set<String> BUILD_FILES = Set.of("pom.xml", "build.gradle", "build.gradle.kts");

    public AnalysisOutcome inspect(String filename, byte[] bytes) throws IOException {
        if (bytes.length == 0) {
            return AnalysisOutcome.failed("Файл пуст.");
        }
        String lowerName = filename.toLowerCase(Locale.ROOT);
        if (lowerName.endsWith(".zip")) {
            return inspectZip(bytes);
        }
        if (lowerName.endsWith(".java")) {
            String source = utf8(bytes);
            if (source == null) {
                return AnalysisOutcome.failed("Ожидался Java-исходник в кодировке UTF-8.");
            }
            if (!TYPE.matcher(source).find() || !MAIN.matcher(source).find()) {
                return AnalysisOutcome.failed("В Java-файле требуется объявление типа и метод public static void main(String[] args).");
            }
            return new AnalysisOutcome(true, List.of("Java-исходник в UTF-8.", "Найдены объявление типа и точка входа main."));
        }
        return AnalysisOutcome.failed("Поддерживаются отдельный файл .java и архив проекта .zip.");
    }

    private AnalysisOutcome inspectZip(byte[] bytes) throws IOException {
        Path archive = Files.createTempFile("vyshebuild-", ".zip");
        try {
            Files.write(archive, bytes);
            try (ZipFile zip = new ZipFile(archive.toFile())) {
                return checkArchive(zip);
            } catch (IOException | IllegalArgumentException exception) {
                return AnalysisOutcome.failed("ZIP повреждён или содержит неподдерживаемые записи.");
            }
        } finally {
            Files.deleteIfExists(archive);
        }
    }

    private AnalysisOutcome checkArchive(ZipFile zip) throws IOException {
        if (zip.size() > MAX_ENTRIES) {
            return AnalysisOutcome.failed("В ZIP должно быть не больше 500 записей.");
        }
        Set<String> names = new HashSet<>();
        Set<String> descriptors = new HashSet<>();
        Set<String> sourceRoots = new HashSet<>();
        int inflatedBytes = 0;
        var entries = zip.entries();
        while (entries.hasMoreElements()) {
            ZipEntry entry = entries.nextElement();
            String name = entry.getName();
            if (!isRelativePath(name) || !names.add(name)) {
                return AnalysisOutcome.failed("В ZIP обнаружен недопустимый или повторяющийся путь.");
            }
            long size = entry.getSize();
            if (entry.isDirectory() && size == 0) {
                continue;
            }
            if (size < 0 || size > MAX_ENTRY_BYTES || size > MAX_INFLATED_BYTES - inflatedBytes) {
                return AnalysisOutcome.failed("Превышен лимит распаковки: 2 МиБ на файл и 20 МиБ на архив.");
            }
            byte[] data;
            try (var input = zip.getInputStream(entry)) {
                data = input.readNBytes((int) size + 1);
            }
            CRC32 crc = new CRC32();
            crc.update(data);
            if (data.length != size || crc.getValue() != entry.getCrc()) {
                return AnalysisOutcome.failed("Размер или контрольная сумма записи ZIP не совпали.");
            }
            inflatedBytes += data.length;
            if (entry.isDirectory()) {
                return AnalysisOutcome.failed("В ZIP обнаружен каталог с содержимым.");
            }
            String basename = name.substring(name.lastIndexOf('/') + 1);
            if (BUILD_FILES.contains(basename) && data.length > 0) {
                String descriptor = utf8(data);
                if (descriptor != null && !descriptor.isBlank()) {
                    descriptors.add(name);
                }
            }

            var sourcePath = PROJECT_SOURCE.matcher(name);
            if (sourcePath.matches()) {
                String source = utf8(data);
                if (source != null && TYPE.matcher(source).find()) {
                    sourceRoots.add(sourcePath.group(1));
                }
            }
        }
        if (descriptors.isEmpty()) {
            return AnalysisOutcome.failed("Не найден непустой pom.xml, build.gradle или build.gradle.kts.");
        }
        boolean layoutFound = sourceRoots.stream()
                .anyMatch(root -> BUILD_FILES.stream().anyMatch(file -> descriptors.contains(root + file)));
        if (!layoutFound) {
            return AnalysisOutcome.failed("Рядом с файлом сборки ожидается src/main/java с Java-исходником.");
        }
        return new AnalysisOutcome(true, List.of(
                "Проверены пути, размеры и контрольные суммы записей ZIP.",
                "В одном корне найдены файл сборки Maven или Gradle и Java-исходник в src/main/java."));
    }

    private boolean isRelativePath(String name) {
        String path = name.endsWith("/") ? name.substring(0, name.length() - 1) : name;
        if (path.indexOf('\\') >= 0 || path.indexOf(':') >= 0 || path.codePoints().anyMatch(Character::isISOControl)) {
            return false;
        }
        for (String segment : path.split("/", -1)) {
            if (segment.isEmpty() || segment.equals(".") || segment.equals("..")) {
                return false;
            }
        }
        return true;
    }

    private String utf8(byte[] bytes) {
        try {
            return StandardCharsets.UTF_8.newDecoder().decode(ByteBuffer.wrap(bytes)).toString();
        } catch (CharacterCodingException exception) {
            return null;
        }
    }
}
