package cn.algoflow.coach;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.util.List;
public final class Models {
    private Models() {}
    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Session(@NotBlank String id, @NotBlank String problemId,
        @NotBlank String recordedAt, @NotBlank @Pattern(regexp="AC|WA|TLE|UNFINISHED") String verdict,
        @NotBlank String source, @NotBlank @Pattern(regexp="INDEPENDENT|HINT|SOLUTION") String assistanceLevel,
        @NotNull @Min(1) @Max(5) Integer selfRating, @Min(0) @Max(100) Integer masteryPercent,
        @Min(0) Integer durationSeconds, List<@NotBlank String> errorTypes, String note, String updatedAt) {
        public int mastery() { return masteryPercent == null ? selfRating * 20 : masteryPercent; }
    }
    public record Request(@NotNull @Size(max=10000) List<@NotNull @Valid Session> sessions,
        @Min(1) @Max(3) Integer limit, @Min(1) @Max(3) Integer count,
        String topicId, String difficulty, @Min(7) @Max(7) Integer days,
        @Min(1) @Max(480) Integer minutesPerDay, List<String> legacyCompletedIds) {}
    @JsonIgnoreProperties(ignoreUnknown=true)
    public record Problem(String id, String title, List<String> topicIds, List<String> leafTopicIds, String difficulty) {}
    public record WeakTopic(String topicId, String name, String reason, List<String> evidenceProblemIds, int sampleSize) {}
    public record ErrorPattern(String type, int count, String advice) {}
    public record Analysis(String mode, List<WeakTopic> weakTopics, List<ErrorPattern> errorPatterns, String summary) {}
    public record Item(String problemId, String kind, String reason) {}
    public record Recommendation(String mode, List<Item> items) {}
    public record Task(String problemId, String action, String reason, int estimatedMinutes) {}
    public record Day(int day, List<Task> tasks) {}
    public record Plan(String mode, List<Day> days) {}

    public record Message(@NotBlank @Pattern(regexp="user|assistant") String role,
                          @NotBlank @Size(max=16000) String content) {}
    public record Context(@NotBlank @Size(max=120) String page, String problemId,
                          @Size(max=10000) List<@NotNull @Valid Session> sessions,
                          List<String> legacyCompletedIds) {}
    public record ChatRequest(@NotEmpty @Size(max=30) List<@NotNull @Valid Message> messages,
                              @NotNull @Valid Context context) {}
    public record ChatReply(String mode, String reply) {}
}
