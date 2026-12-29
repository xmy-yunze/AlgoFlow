package cn.algoflow.coach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;
@SpringBootTest(properties = {"RADEON_API_KEY=", "coach.mock=false"})
@AutoConfigureMockMvc
class CoachHttpTest {
    @Autowired MockMvc mvc;
    @Test void emptyAnalysisAndHealth() throws Exception {
        mvc.perform(get("/api/health")).andExpect(status().isOk()).andExpect(jsonPath("$.mock").value(true))
            .andExpect(jsonPath("$.modelConfigured").value(false));
        mvc.perform(post("/api/coach/analysis").contentType("application/json").content("{\"sessions\":[],\"futureField\":true}"))
            .andExpect(status().isOk()).andExpect(jsonPath("$.mode").value("RULE_FALLBACK"));
    }
    @Test void invalidRequestsAre400() throws Exception {
        for(String body : new String[]{"{}","{\"sessions\":null}","{\"sessions\":[{}]}","{\"sessions\":[],\"count\":4}","{\"sessions\":[null]}","{bad"})
            mvc.perform(post("/api/coach/recommend").contentType("application/json").content(body)).andExpect(status().isBadRequest());
        mvc.perform(post("/api/coach/review-plan").contentType("application/json").content("{\"sessions\":[]}"))
            .andExpect(status().isBadRequest());
    }

    @Test void fullSessionsSucceedOnAllThreeEndpoints() throws Exception {
        String body = """
            {"sessions":[{"id":"full","problemId":"LUOGU:P2249","recordedAt":"2026-12-26T10:00:00+08:00",
            "verdict":"WA","source":"MANUAL","assistanceLevel":"INDEPENDENT","selfRating":2,
            "masteryPercent":40,"durationSeconds":900,"errorTypes":["边界错误"],"note":"检查边界",
            "updatedAt":"2026-12-26T10:01:00+08:00"}],"minutesPerDay":30,"topicId":"","difficulty":""}
            """;
        for (String path : new String[]{"analysis","recommend","review-plan"})
            mvc.perform(post("/api/coach/"+path).contentType("application/json").content(body))
                .andExpect(status().isOk()).andExpect(jsonPath("$.mode").value("RULE_FALLBACK"));
    }
    @Test void unknownAndNullLegacyAreIgnored() throws Exception {
        mvc.perform(post("/api/coach/analysis").contentType("application/json").content("""
            {"sessions":[{"id":"unknown","problemId":"missing","recordedAt":"x","verdict":"AC",
            "source":"MANUAL","assistanceLevel":"INDEPENDENT","selfRating":5}],"legacyCompletedIds":[null,"missing"]}
            """))
            .andExpect(status().isOk()).andExpect(jsonPath("$.summary").value(org.hamcrest.Matchers.containsString("1 条记录对应题目不在题库")))
            .andExpect(jsonPath("$.weakTopics").isEmpty());
    }
    @Test void allowedCorsPreflight() throws Exception {
        for (String origin : new String[]{"http://127.0.0.1:5173","https://127.0.0.1:43210",
                "https://algo-flow-mauve.vercel.app","http://localhost:5173","http://192.168.1.2:5173",
                "http://10.1.2.3:5173","http://172.31.0.1:5173"})
            mvc.perform(options("/api/coach/analysis").header("Origin",origin)
                .header("Access-Control-Request-Method","POST").header("Access-Control-Request-Headers","Content-Type, Accept"))
                .andExpect(status().isOk()).andExpect(header().string("Access-Control-Allow-Origin",origin))
                .andExpect(header().doesNotExist("Access-Control-Allow-Credentials"))
                .andExpect(header().string("Access-Control-Allow-Headers",org.hamcrest.Matchers.containsString("Accept")));
    }

    @Test void rejectUntrustedCorsPreflight() throws Exception {
        for (String origin : new String[]{"https://other.vercel.app","http://192.168.1.2.example.org:5173",
                "http://172.32.0.1:5173","http://10.0.0.1:9999"})
            mvc.perform(options("/api/coach/chat").header("Origin",origin)
                .header("Access-Control-Request-Method","POST"))
                .andExpect(status().isForbidden()).andExpect(header().doesNotExist("Access-Control-Allow-Origin"));
    }

    @Test void chatWithoutKeyAndInvalidRole() throws Exception {
        String body = """
            {"messages":[{"role":"user","content":"提示"}],"context":{"page":"today","problemId":"LUOGU:P2249"}}
            """;
        mvc.perform(post("/api/coach/chat").contentType("application/json").content(body))
            .andExpect(status().isOk()).andExpect(jsonPath("$.mode").value("RULE_FALLBACK"))
            .andExpect(jsonPath("$.reply").isNotEmpty());
        mvc.perform(post("/api/coach/chat").contentType("application/json").content(body.replace("user","system")))
            .andExpect(status().isBadRequest());
    }
}
