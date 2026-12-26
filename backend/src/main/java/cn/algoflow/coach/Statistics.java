package cn.algoflow.coach;
import java.util.*;
import static cn.algoflow.coach.Models.*;
public record Statistics(Map<String,Session> latest, Set<String> completed, Set<String> review, Set<String> independentAc) {
    public static Statistics from(List<Session> sessions, List<String> legacy) {
        Map<String,Session> latest = new LinkedHashMap<>();
        Set<String> independent = new HashSet<>(), completed = new HashSet<>(), review = new HashSet<>();
        for (Session s : sessions) {
            latest.put(s.problemId(), s);
            if ("AC".equals(s.verdict()) && "INDEPENDENT".equals(s.assistanceLevel())) independent.add(s.problemId());
        }
        if (legacy != null) for (String id : legacy) if (id != null && !id.isBlank() && !latest.containsKey(id)) completed.add(id);
        latest.forEach((id,s) -> {
            if ("AC".equals(s.verdict())) {
                completed.add(id);
                if (s.mastery() < 80 || !"INDEPENDENT".equals(s.assistanceLevel())) review.add(id);
            }
        });
        return new Statistics(Map.copyOf(latest), Set.copyOf(completed), Set.copyOf(review), Set.copyOf(independent));
    }
}
