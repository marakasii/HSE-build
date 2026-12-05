package studying.build.analyze.report.model;

import java.util.List;

public record AnalysisOutcome(boolean successful, List<String> log) {
    public static AnalysisOutcome failed(String message) {
        return new AnalysisOutcome(false, List.of(message));
    }
}
