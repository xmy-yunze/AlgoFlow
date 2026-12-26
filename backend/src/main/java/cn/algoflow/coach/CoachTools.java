package cn.algoflow.coach;
import dev.langchain4j.agent.tool.Tool;
import java.util.List;
import static cn.algoflow.coach.Models.*;
/** Request-scoped by construction: never install as a singleton holding personal data. */
public final class CoachTools {
    private final Catalog catalog;
    private final CoachService service;
    private final Request request;
    public CoachTools(Catalog catalog, CoachService service, Request request) {
        this.catalog=catalog; this.service=service; this.request=request;
    }
    @Tool("查询当前请求的专题统计") public Analysis topicStatistics() { return service.analysis(request); }
    @Tool("查询已过滤的候选题，最多返回三道") public List<Item> candidates() { return service.recommend(request).items(); }
    @Tool("通过真实 ID 查询题库只读元信息") public Problem problem(String problemId) { return catalog.get(problemId); }
}
