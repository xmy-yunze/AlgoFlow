package cn.algoflow.coach;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.*;
import java.util.*;
import static org.assertj.core.api.Assertions.*;
import static cn.algoflow.coach.Models.*;
class CoachTest {
    Session session(String id,String verdict,String assistance,Integer mastery,int rating,String date) {
        return new Session(id,"LUOGU:P2249",date,verdict,"MANUAL",assistance,rating,mastery,null,List.of(),"",null);
    }
    @Test void arrayLastWinsAndIndependentAcIsHistorical() {
        var earlier=session("a","AC","INDEPENDENT",100,5,"2030-01-01");
        var last=session("b","WA","SOLUTION",20,1,"2020-01-01");
        var s=Statistics.from(List.of(earlier,last),List.of("LUOGU:P2249","legacy"));
        assertThat(s.completed()).containsExactly("legacy");
        assertThat(s.independentAc()).contains("LUOGU:P2249");
        assertThat(s.review()).isEmpty();
    }
    @Test void reviewUsesLatestAcAndMasteryOrAssistance() {
        for (var row : List.of(session("a","AC","INDEPENDENT",79,5,"x"),session("b","AC","SOLUTION",100,5,"x")))
            assertThat(Statistics.from(List.of(row),null).review()).contains("LUOGU:P2249");
        assertThat(Statistics.from(List.of(session("a","AC","INDEPENDENT",80,4,"x")),null).review()).isEmpty();
    }
    @Test void missingMasteryUsesRatingTimesTwenty() {
        var row=session("a","AC","INDEPENDENT",null,3,"x");
        assertThat(row.mastery()).isEqualTo(60);
        assertThat(Statistics.from(List.of(row),null).review()).contains(row.problemId());
    }
    Catalog catalog() throws Exception { return new Catalog(new ObjectMapper().configure(com.fasterxml.jackson.databind.DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES,false),"../src/data/problem-catalog.json"); }
    Request request(List<Session> rows) { return new Request(rows,null,3,null,null,7,30,null); }
    @Test void recommendedIdsExistAndNewExcludesCompleted() throws Exception {
        var catalog=catalog(); var service=new CoachService(catalog);
        var r=request(List.of(session("a","AC","INDEPENDENT",100,5,"x")));
        var result=service.recommend(r);
        assertThat(result.items()).hasSize(3);
        for(var item:result.items()) {
            assertThat(catalog.get(item.problemId())).isNotNull();
            if(item.kind().equals("NEW")) assertThat(item.problemId()).isNotEqualTo("LUOGU:P2249");
        }
        var plan=service.plan(r);
        assertThat(plan.days()).hasSize(7);
        for(var day:plan.days()) {
            assertThat(day.tasks().stream().mapToInt(Task::estimatedMinutes).sum()).isLessThanOrEqualTo(30);
            day.tasks().forEach(t->assertThat(catalog.get(t.problemId())).isNotNull());
        }
    }
    @Test void emptySessionsGivesExplicitInsufficientEvidence() throws Exception {
        var service=new CoachService(catalog()); var r=request(List.of());
        assertThat(service.analysis(r).summary()).contains("证据不足");
        assertThat(service.analysis(r).weakTopics()).isEmpty();
        assertThat(service.recommend(r).items()).allMatch(i->i.kind().equals("NEW"));
    }

    @Test void cleanedInputAndBlankFilters() throws Exception {
        var service=new CoachService(catalog());
        var unknown=new Session("u","missing","x","AC","MANUAL","INDEPENDENT",5,100,0,List.of(),"",null);
        var r=new Request(List.of(unknown),null,3,"","",7,30,Arrays.asList(null,"missing","LUOGU:P2249"));
        assertThat(service.analysis(r).summary()).contains("1 条记录对应题目不在题库","2 个无效");
        var clean=new Request(List.of(),null,3,null,null,7,30,List.of("LUOGU:P2249"));
        assertThat(service.recommend(r)).isEqualTo(service.recommend(clean));
        assertThat(service.recommend(r).items()).hasSize(3).noneMatch(item->item.problemId().equals("LUOGU:P2249"));
        assertThat(service.plan(r)).isEqualTo(service.plan(clean));
        assertThat(Statistics.from(List.of(),Arrays.asList((String)null)).completed()).isEmpty();
    }
    @Test void masteredTopicsExcludedAndCurrentFailureExplained() throws Exception {
        var service=new CoachService(catalog());
        var ac=session("a","AC","INDEPENDENT",100,5,"x");
        assertThat(service.analysis(request(List.of(ac,ac,ac))).weakTopics()).isEmpty();
        var wa=session("w","WA","INDEPENDENT",20,1,"x");
        assertThat(service.analysis(request(List.of(ac,ac,wa))).weakTopics())
            .isNotEmpty().allMatch(w->w.reason().contains("存在未通过题"));
        assertThat(service.recommend(request(List.of(wa))).items().get(0).kind()).isEqualTo("REDO");
    }
    @Test void plansDoNotAddTinyRemainderTasks() throws Exception {
        var service=new CoachService(catalog());
        for(int budget : new int[]{15,26,30,40,51,60}) {
            var r=new Request(List.of(),null,3,null,null,7,budget,null);
            for(var day:service.plan(r).days()) {
                assertThat(day.tasks()).allMatch(task->task.estimatedMinutes()>=15);
                assertThat(day.tasks().stream().mapToInt(Task::estimatedMinutes).sum()).isLessThanOrEqualTo(budget);
            }
        }
    }

    @Test void chineseAdviceAndHealthConfiguration() throws Exception {
        var service=new CoachService(catalog());
        var types=List.of("思路错误","边界错误","代码实现错误","复杂度超时","知识点不熟悉");
        var row=new Session("a","LUOGU:P2249","x","WA","MANUAL","INDEPENDENT",2,40,900,types,"",null);
        var patterns=service.analysis(request(List.of(row))).errorPatterns();
        assertThat(patterns).hasSize(5);
        assertThat(patterns.stream().map(ErrorPattern::advice).distinct().count()).isEqualTo(5);
        assertThat(new CoachController(new CoachModel(service, catalog(), java.util.UUID.randomUUID().toString(), false, "test", "http://127.0.0.1")).health())
            .containsEntry("mock",false).containsEntry("modelConfigured",true);
    }
}
