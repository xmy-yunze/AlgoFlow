package cn.algoflow.coach;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.*;

import java.net.InetSocketAddress;
import java.util.*;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

import static cn.algoflow.coach.Models.*;
import static org.assertj.core.api.Assertions.assertThat;

class CoachModelTest {
    private final ObjectMapper json = new ObjectMapper();
    private final Queue<JsonNode> calls = new ConcurrentLinkedQueue<>();
    private final Queue<String> replies = new ConcurrentLinkedQueue<>();
    private final Request request = new Request(List.of(new Session("a","LUOGU:P2249","x","WA",
        "MANUAL","INDEPENDENT",2,40,900,List.of("边界错误"),"private-note",null)),
        null,1,null,null,7,30,null);
    private final CountDownLatch release = new CountDownLatch(1);
    private HttpServer server;
    private Catalog catalog;
    private CoachService rules;
    private CoachModel coach;
    private String url;

    @BeforeEach void start() throws Exception {
        catalog = new Catalog(json, "../src/data/problem-catalog.json");
        rules = new CoachService(catalog);
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/v1/chat/completions", exchange -> {
            try (exchange) {
                calls.add(json.readTree(exchange.getRequestBody()));
                String content = replies.poll();
                if ("stall".equals(content)) {
                    try {
                        release.await(65, TimeUnit.SECONDS);
                    } catch (InterruptedException e) {
                        Thread.currentThread().interrupt();
                    }
                    return;
                }
                if (content == null) {
                    exchange.sendResponseHeaders(429, -1);
                    return;
                }
                byte[] body = json.writeValueAsBytes(Map.of("model","local","choices",List.of(
                    Map.of("index",0,"finish_reason","stop","message",Map.of("role","assistant","content",content)))));
                exchange.getResponseHeaders().add("Content-Type","application/json");
                exchange.sendResponseHeaders(200, body.length);
                exchange.getResponseBody().write(body);
            }
        });
        server.start();
        url = "http://127.0.0.1:"+server.getAddress().getPort()+"/v1";
        coach = new CoachModel(rules, catalog, UUID.randomUUID().toString(), false, "local", url);
    }

    @AfterEach void stop() {
        release.countDown();
        coach.close();
        server.stop(0);
    }

    @Test void forcedMockKeepsConfigurationAndNeverCalls() {
        var mock = new CoachModel(rules,catalog,UUID.randomUUID().toString(),true,"local",url);
        assertThat(new CoachController(mock).health()).containsEntry("mock",true).containsEntry("modelConfigured",true);
        assertThat(mock.recommend(request)).isEqualTo(rules.recommend(request));
        assertThat(calls).isEmpty();
    }

    @Test void invalidJsonAndTrailingDataFallBack() {
        replies.add("not JSON");
        replies.add("{\"summary\":\"ok\",\"topics\":[\"a\"],\"errors\":[\"b\"]} garbage");
        assertThat(coach.analysis(request)).isEqualTo(rules.analysis(request));
        assertThat(calls).hasSize(2);
    }

    private String picks(List<String> ids) throws Exception {
        return json.writeValueAsString(Map.of("items",ids.stream()
            .map(id -> Map.of("problemId",id,"reason","手推边界样例")).toList()));
    }

    @Test void inventedRecommendationAndCompletedQuestionAreRejected() throws Exception {
        replies.add(picks(List.of("missing")));
        replies.add(picks(List.of("missing")));
        assertThat(coach.recommend(request)).isEqualTo(rules.recommend(request));
        var completed = new Request(List.of(),null,1,null,null,7,30,List.of("LUOGU:P2249"));
        replies.add(picks(List.of("LUOGU:P2249")));
        replies.add(picks(List.of("LUOGU:P2249")));
        assertThat(coach.recommend(completed)).isEqualTo(rules.recommend(completed));
        assertThat(calls).hasSize(4);
    }

    @Test void stalledProviderReturnsRulesBeforeFrontendTimeout() {
        replies.add("stall");
        long start = System.nanoTime();
        assertThat(coach.recommend(request)).isEqualTo(rules.recommend(request));
        assertThat(TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - start)).isBetween(49000L, 59999L);
        assertThat(calls).hasSize(1);
    }

    @Test void rateLimitIsBounded() {
        assertThat(coach.recommend(request)).isEqualTo(rules.recommend(request));
        assertThat(calls).hasSize(2);
    }

    @Test void validResponsesPreserveFactsAndWireFormat() throws Exception {
        replies.add("{\"summary\":\"练习二分\",\"topics\":[\"检查区间\"],\"errors\":[\"手推样例\"]}");
        var analysis = coach.analysis(request);
        assertThat(analysis.mode()).isEqualTo("AI");
        assertThat(analysis.weakTopics().get(0).sampleSize()).isOne();
        assertThat(analysis.weakTopics().get(0).evidenceProblemIds()).containsExactly("LUOGU:P2249");
        assertThat(analysis.errorPatterns()).containsExactly(new ErrorPattern("边界错误",1,"手推样例"));
        replies.add("{}");
        replies.add(picks(List.of("LUOGU:P2249")));
        assertThat(coach.recommend(request)).isEqualTo(new Recommendation("AI",
            List.of(new Item("LUOGU:P2249","REDO","手推边界样例"))));
        var plan = rules.plan(request);
        var ids = plan.days().stream().flatMap(d -> d.tasks().stream()).map(Task::problemId).toList();
        replies.add(picks(ids));
        Plan result = coach.plan(request);
        assertThat(result.mode()).isEqualTo("AI");
        assertThat(result.days()).hasSize(7);
        assertThat(result.days().stream().flatMap(d -> d.tasks().stream()).map(Task::problemId))
            .containsExactlyElementsOf(ids);
        assertThat(calls).hasSize(4).allSatisfy(call -> {
            assertThat(call.at("/messages/0/role").asText()).isEqualTo("system");
            assertThat(call.at("/messages/1/role").asText()).isEqualTo("user");
            assertThat(call.at("/response_format/type").asText()).isEqualTo("json_object");
            assertThat(call.path("model").asText()).isEqualTo("local");
            assertThat(call.toString()).doesNotContain("private-note");
        });
    }

    @Test void invalidPlanIsDiscardedInFull() throws Exception {
        var plan = rules.plan(request);
        var ids = new ArrayList<>(plan.days().stream().flatMap(d -> d.tasks().stream()).map(Task::problemId).toList());
        ids.set(6,"missing");
        replies.add(picks(ids));
        ids.set(6,ids.get(0));
        replies.add(picks(ids));
        assertThat(coach.plan(request)).isEqualTo(plan);
        assertThat(calls).hasSize(2);
    }

    @Test void chatUsesContextAndValidatesRecommendations() {
        var chat = new ChatRequest(List.of(new Message("user","类似题推荐")),
            new Context("problem","LUOGU:P2249",request.sessions(),null));
        replies.add("""
            {"reply":"试试双指针","problemIds":["LUOGU:P1102"]}
            """);
        var result = coach.chat(chat);
        assertThat(result.mode()).isEqualTo("AI");
        assertThat(result.reply()).contains("A-B 数对","LUOGU:P1102");
        assertThat(calls.peek().toString()).contains("边界错误","查找","类似题推荐").doesNotContain("private-note");
        for (int i=0; i<2; i++) replies.add("""
            {"reply":"试试这道","problemIds":["missing"]}
            """);
        assertThat(coach.chat(chat).mode()).isEqualTo("RULE_FALLBACK");
        for (int i=0; i<2; i++) replies.add("""
            {"reply":"推荐 LeetCode 999999","problemIds":[]}
            """);
        assertThat(coach.chat(chat).mode()).isEqualTo("RULE_FALLBACK");
        assertThat(coach.chat(chat).mode()).isEqualTo("RULE_FALLBACK"); // HTTP 429
    }
}
