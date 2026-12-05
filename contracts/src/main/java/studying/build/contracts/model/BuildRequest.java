package studying.build.contracts.model;

import java.util.regex.Pattern;

public record BuildRequest(String assignmentId, String filename) {
    private static final Pattern ASSIGNMENT_ID = Pattern.compile("[\\p{L}\\p{N}][\\p{L}\\p{N}._-]{0,79}");

    public BuildRequest {
        if (!isValidAssignmentId(assignmentId)) {
            throw new IllegalArgumentException("Некорректный ID задания.");
        }
        if (!isValidFilename(filename)) {
            throw new IllegalArgumentException("Некорректное имя файла.");
        }
    }

    public static boolean isValidAssignmentId(String id) {
        return id != null && ASSIGNMENT_ID.matcher(id).matches();
    }

    public static boolean isValidFilename(String name) {
        return name != null && !name.isBlank() && name.length() <= 180
                && !name.equals(".") && !name.equals("..") && !name.contains("/") && !name.contains("\\")
                && name.codePoints().noneMatch(Character::isISOControl);
    }
}
