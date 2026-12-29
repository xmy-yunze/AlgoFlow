package cn.algoflow.coach;

import com.fasterxml.jackson.core.JsonParser;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.ObjectMapper;
import dev.langchain4j.model.chat.ChatModel;
import dev.langchain4j.model.openai.OpenAiChatModel;
import dev.langchain4j.service.AiServices;
import jakarta.annotation.PreDestroy;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.util.*;
import java.util.concurrent.*;
import java.util.stream.IntStream;

import static cn.algoflow.coach.Models.*;

@Service
public class CoachModel {
    private static final ObjectMapper JSON = new ObjectMapper()
        .enable(JsonParser.Feature.STRICT_DUPLICATE_DETECTION)
        .enable(DeserializationFeature.FAIL_ON_TRAILING_TOKENS);
    private final CoachService rules;
    private final Catalog catalog;
    private final ChatModel model;
    private final boolean configured;
    // Leave time for fallback and transport before the UI's 60 second deadline.
    private final ExecutorService workers = new ThreadPoolExecutor(0, 4, 30, TimeUnit.SECONDS,
        new SynchronousQueue<>());

    CoachModel(CoachService rules, Catalog catalog, @Value("${RADEON_API_KEY:}") String key,
               @Value("${coach.mock}") boolean forceMock, @Value("${coach.model}") String name,
               @Value("${coach.base-url}") String url) {
        this.rules = rules;
        this.catalog = catalog;
        this.configured = !key.isBlank();
        this.model = forceMock || !configured ? null : client(key, name, url);
    }

    private static ChatModel client(String key, String name, String url) {
        try {
            return OpenAiChatModel.builder().baseUrl(url).apiKey(key.strip()).modelName(name)
                .responseFormat("json_object").timeout(Duration.ofSeconds(55)).maxRetries(0)
                .logRequests(false).logResponses(false).build();
        } catch (RuntimeException invalidConfiguration) {
            return null;
        }
    }

    boolean configured() { return configured; }
    boolean mock() { return model == null; }
    @PreDestroy void close() { workers.shutdownNow(); }

    private interface Generation<T> { T run(CoachAiService ai) throws Exception; }

    private <T> T generate(Request request, T fallback, Generation<T> generation) {
        if (mock()) return fallback;
        Future<T> future = null;
        try {
            long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(50);
            future = workers.submit(() -> {
                var ai = AiServices.builder(CoachAiService.class).chatModel(model)
                    .tools(new CoachTools(catalog, rules, request)).maxToolCallingRoundTrips(4).build();
                for (int attempt = 0; attempt < 2; attempt++) {
                    if (Thread.currentThread().isInterrupted() || System.nanoTime() >= deadline) break;
                    try {
                        return generation.run(ai);
                    } catch (Exception failure) {
                        // Provider errors may contain sensitive request data. Never log or forward them.
                    }
                }
                return fallback;
            });
            return future.get(deadline - System.nanoTime(), TimeUnit.NANOSECONDS);
        } catch (InterruptedException interrupted) {
            Thread.currentThread().interrupt();
        } catch (ExecutionException | TimeoutException | RejectedExecutionException unavailable) {
            // Saturation and timeouts use the same deterministic response.
        } finally {
            if (future != null && !future.isDone()) future.cancel(true);
        }
        return fallback;
    }

    private record Feedback(String summary, List<String> topics, List<String> errors) {}
    private record Pick(String problemId, String reason) {}
    private record Picks(List<Pick> items) {}

    private static void require(boolean valid) {
        if (!valid) throw new IllegalArgumentException("模型输出无效");
    }

    private static String advice(String text) {
        require(text != null && !text.isBlank());
        return text.strip();
    }

    public Analysis analysis(Request request) {
        Analysis facts = rules.analysis(request);
        return generate(request, facts, ai -> {
            String summary = facts.summary().replace("；以下仅为规则建议", "").replace("规则分析：", "");
            String input = JSON.writeValueAsString(Map.of("summary", summary,
                "weakTopics", facts.weakTopics(), "errorPatterns", facts.errorPatterns()));
            Feedback result = JSON.readValue(ai.analysis(input), Feedback.class);
            require(result.topics().size() == facts.weakTopics().size()
                && result.errors().size() == facts.errorPatterns().size());
            var topics = IntStream.range(0, result.topics().size()).mapToObj(i -> {
                WeakTopic t = facts.weakTopics().get(i);
                return new WeakTopic(t.topicId(), t.name(), t.reason()+"。"+advice(result.topics().get(i)),
                    t.evidenceProblemIds(), t.sampleSize());
            }).toList();
            var errors = IntStream.range(0, result.errors().size()).mapToObj(i -> {
                ErrorPattern e = facts.errorPatterns().get(i);
                return new ErrorPattern(e.type(), e.count(), advice(result.errors().get(i)));
            }).toList();
            return new Analysis("AI", topics, errors, summary+"。"+advice(result.summary()));
        });
    }

    private List<Pick> validate(String response, List<String> allowed, int count) throws Exception {
        List<Pick> picks = JSON.readValue(response, Picks.class).items();
        require(picks.size() == count);
        Set<String> remaining = new HashSet<>(allowed);
        for (Pick pick : picks) {
            require(remaining.remove(pick.problemId()) && catalog.get(pick.problemId()) != null);
            advice(pick.reason());
        }
        return picks;
    }

    public Recommendation recommend(Request request) {
        var pool = rules.candidates(request).stream().limit(15).toList();
        var fallback = rules.recommend(request, pool);
        if (pool.isEmpty()) return fallback;
        return generate(request, fallback, ai -> {
            int count = fallback.items().size();
            Map<String, Item> allowed = new LinkedHashMap<>();
            pool.forEach(item -> allowed.put(item.problemId(), item));
            var candidates = pool.stream().map(item -> Map.of("problem", catalog.get(item.problemId()),
                "kind", item.kind(), "priority", item.reason())).toList();
            String input = JSON.writeValueAsString(Map.of("count", count, "candidates", candidates));
            var picks = validate(ai.recommend(input), List.copyOf(allowed.keySet()), count);
            return new Recommendation("AI", picks.stream().map(p ->
                new Item(p.problemId(), allowed.get(p.problemId()).kind(), p.reason())).toList());
        });
    }

    public Plan plan(Request request) {
        Plan fallback = rules.plan(request);
        if (fallback.days().get(0).tasks().isEmpty()) return fallback;
        return generate(request, fallback, ai -> {
            List<String> ids = fallback.days().stream().flatMap(day -> day.tasks().stream())
                .map(Task::problemId).toList();
            var stats = Statistics.from(request.sessions(), request.legacyCompletedIds());
            String input = JSON.writeValueAsString(Map.of("days", fallback.days(),
                "problems", ids.stream().map(catalog::get).toList()));
            var picks = validate(ai.reviewPlan(input), ids, ids.size()).iterator();
            List<Day> days = new ArrayList<>();
            for (Day day : fallback.days()) {
                List<Task> tasks = new ArrayList<>();
                for (Task slot : day.tasks()) {
                    Pick pick = picks.next();
                    require(stats.review().contains(slot.problemId()) == stats.review().contains(pick.problemId()));
                    require(stats.latest().containsKey(slot.problemId()) == stats.latest().containsKey(pick.problemId()));
                    tasks.add(new Task(pick.problemId(), slot.action(), pick.reason(), slot.estimatedMinutes()));
                }
                days.add(new Day(day.day(), List.copyOf(tasks)));
            }
            return new Plan("AI", List.copyOf(days));
        });
    }

    private record Answer(String reply, List<String> problemIds) {}

    public ChatReply chat(ChatRequest chat) {
        var context = chat.context();
        var request = new Request(context.sessions() == null ? List.of() : context.sessions(),
            null, null, null, null, null, null, context.legacyCompletedIds());
        var problem = catalog.get(context.problemId());
        var fallback = new ChatReply("RULE_FALLBACK", "教练暂时无法连接模型。"
            + (problem == null ? "可以打开「总结建议」查看规则版分析和本周计划。" :
                "做《" + problem.title() + "》时，先手推最小样例，写下每一步需要保留的信息，再检查边界。稍后可以再问我。"));
        return generate(request, fallback, ai -> {
            Map<String,Object> input = new LinkedHashMap<>();
            input.put("page", context.page());
            input.put("statistics", rules.analysis(request));
            if (problem != null) {
                input.put("problem", problem);
                var latest = Statistics.from(request.sessions(), List.of()).latest().get(problem.id());
                if (latest != null) {
                    input.put("verdict", latest.verdict());
                    input.put("errors", latest.errorTypes());
                }
            }
            input.put("candidates", catalog.all().stream()
                .filter(p -> problem == null || !Collections.disjoint(problem.leafTopicIds(), p.leafTopicIds()))
                .filter(p -> !p.equals(problem)).limit(12).toList());
            input.put("messages", chat.messages());
            var answer = JSON.readValue(ai.chat(JSON.writeValueAsString(input)), Answer.class);
            String reply = advice(answer.reply());
            // Only the server may append problem references. Reject inline IDs and links.
            require(!reply.matches("(?is).*(?:https?://|(?:LUOGU|LEETCODE|力扣|洛谷|LC)[ #：:]*[P0-9]|\\bP[0-9]{3,}|《[^》]+》).*"));
            if (answer.problemIds() != null) {
                Set<String> ids = new LinkedHashSet<>(answer.problemIds());
                require(ids.size() <= 3);
                for (String id : ids) {
                    Problem pick = catalog.get(id);
                    require(pick != null);
                    reply += "\n《" + pick.title() + "》 · " + pick.id();
                }
            }
            return new ChatReply("AI", reply);
        });
    }
}
