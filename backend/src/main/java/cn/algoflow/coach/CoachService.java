package cn.algoflow.coach;
import org.springframework.stereotype.Service;
import java.util.*;
import static cn.algoflow.coach.Models.*;
@Service
public class CoachService {
    private final Catalog catalog;
    public CoachService(Catalog catalog) { this.catalog = catalog; }
    private Request clean(Request r) {
        return new Request(r.sessions().stream().filter(s -> catalog.get(s.problemId()) != null).toList(),
            r.limit(), r.count(), r.topicId(), r.difficulty(), r.days(), r.minutesPerDay(),
            r.legacyCompletedIds() == null ? List.of() : r.legacyCompletedIds().stream()
                .filter(id -> id != null && catalog.get(id) != null).toList());
    }
    public Analysis analysis(Request input) {
        Request r = clean(input);
        long ignored = input.sessions().size() - r.sessions().size();
        long ignoredLegacy = input.legacyCompletedIds() == null ? 0 : input.legacyCompletedIds().size() - r.legacyCompletedIds().size();
        Statistics stats = Statistics.from(r.sessions(), r.legacyCompletedIds());
        Map<String,List<Session>> groups = new TreeMap<>();
        for (Session s : r.sessions()) for (String t : catalog.get(s.problemId()).leafTopicIds())
            groups.computeIfAbsent(t, k -> new ArrayList<>()).add(s);
        List<WeakTopic> weak = new ArrayList<>();
        groups.forEach((t,rows) -> {
            List<String> ids = rows.stream().map(Session::problemId).distinct().toList();
            long unresolved = ids.stream().filter(id -> !stats.completed().contains(id)).count();
            long dependent = ids.stream().filter(stats.review()::contains).count();
            if (rows.size() >= 3 && unresolved == 0 && dependent == 0) return;
            String reason = unresolved > 0 ? "存在未通过题待修复：" + unresolved + " 题" :
                dependent > 0 ? "AC 但掌握不足或依赖提示/题解：" + dependent + " 题待复习" : "练得少：证据不足，至少积累 3 次训练后再判断";
            if (rows.size() < 3 && (unresolved > 0 || dependent > 0)) reason += "；证据不足，至少积累 3 次训练后再判断";
            weak.add(new WeakTopic(t,catalog.name(t),reason,ids,rows.size()));
        });
        weak.sort(Comparator.<WeakTopic>comparingInt(w -> weakness(w, stats)).reversed().thenComparing(WeakTopic::topicId));
        Map<String,Integer> errors = new TreeMap<>();
        for (Session s : r.sessions()) if (s.errorTypes()!=null) for (String e : new HashSet<>(s.errorTypes())) errors.merge(e,1,Integer::sum);
        var patterns = errors.entrySet().stream().sorted(Map.Entry.<String,Integer>comparingByValue().reversed().thenComparing(Map.Entry.comparingByKey()))
            .map(e -> new ErrorPattern(e.getKey(),e.getValue(),advice(e.getKey()))).toList();
        return new Analysis("RULE_FALLBACK", weak.stream().limit(r.limit()==null?3:r.limit()).toList(),patterns,
            (r.sessions().size()<3 ? "证据不足：训练样本少于 3 条；以下仅为规则建议" : "规则分析："+r.sessions().size()+" 次训练，"+stats.completed().size()+" 题最新通过，"+stats.independentAc().size()+" 题历史独立 AC；专题样本可重叠，不能相加") + (ignored > 0 ? "；已忽略 " + ignored + " 条记录对应题目不在题库" : "")
            + (ignoredLegacy > 0 ? "；已忽略 " + ignoredLegacy + " 个无效或不在题库的 legacy id" : ""));
    }
    private String advice(String type) {
        return switch (type) {
            case "思路错误" -> "先写清解题思路与关键不变量，再对照题解检查推导";
            case "边界错误" -> "补测空集、最小最大值及临界边界，检查下标与条件";
            case "代码实现错误" -> "逐步跟踪变量和控制流，用小样例定位实现偏差";
            case "复杂度超时" -> "估算时间复杂度与数据规模，优化瓶颈后再验证";
            case "知识点不熟悉" -> "复习相关知识点，先做基础练习再重做本题";
            default -> "回看训练记录，定位错因后重做验证";
        };
    }
    private String newReason(Problem p, Request r, Set<String> weak) {
        boolean hit = p.leafTopicIds().stream().anyMatch(weak::contains);
        long samples = r.sessions().stream().filter(row -> catalog.get(row.problemId()).leafTopicIds().stream()
            .anyMatch(p.leafTopicIds()::contains)).count();
        return samples < 3 ? (hit ? "探索样本不足专题；证据不足" : "探索新专题；证据不足") :
            hit ? "补强当前薄弱专题" : "拓展专题训练；已有充足样本";
    }
    private int weakness(WeakTopic w, Statistics s) {
        return w.evidenceProblemIds().stream().mapToInt(id -> !s.completed().contains(id)?4:s.review().contains(id)?2:0).sum();
    }
    public List<Item> candidates(Request input) {
        Request r = clean(input);
        Statistics s = Statistics.from(r.sessions(),r.legacyCompletedIds());
        Set<String> weak = new HashSet<>(analysis(r).weakTopics().stream().map(WeakTopic::topicId).toList());
        return catalog.all().stream().filter(p -> r.topicId()==null || r.topicId().isBlank() || p.topicIds().contains(r.topicId()))
            .filter(p -> r.difficulty()==null || r.difficulty().isBlank() || r.difficulty().equals(p.difficulty()))
            .filter(p -> !s.completed().contains(p.id()) || s.review().contains(p.id()))
            .sorted(Comparator.<Problem>comparingInt(p -> s.latest().containsKey(p.id()) && !s.completed().contains(p.id())?0:s.review().contains(p.id())?1:2)
                .thenComparingInt(p -> p.leafTopicIds().stream().anyMatch(weak::contains)?0:1).thenComparing(Problem::id))
            .map(p -> new Item(p.id(),s.latest().containsKey(p.id()) || s.completed().contains(p.id()) ? "REDO":"NEW",
                s.review().contains(p.id())?"巩固待复习题":s.latest().containsKey(p.id())?"优先修复未通过题":newReason(p, r, weak)))
            .toList();
    }
    public Recommendation recommend(Request r) { return recommend(r, candidates(r)); }
    Recommendation recommend(Request r, List<Item> pool) {
        return new Recommendation("RULE_FALLBACK", pool.stream().limit(r.count()==null?3:r.count()).toList());
    }
    public Plan plan(Request r) {
        if (r.minutesPerDay()==null) throw new IllegalArgumentException("minutesPerDay 必填，范围 1–480");
        List<Item> candidates = candidates(r);
        List<Day> days = new ArrayList<>(); int cursor=0;
        for (int day=1;day<=7;day++) {
            int remaining=r.minutesPerDay(); List<Task> tasks=new ArrayList<>();
            while (remaining>0 && cursor<candidates.size()) {
                if (remaining < 15 && !tasks.isEmpty()) break;
                Item item=candidates.get(cursor++); int minutes=Math.min(25,remaining);
                tasks.add(new Task(item.problemId(),item.kind(),item.reason()+"；预计时间为规则分配，可分段继续",minutes)); remaining-=minutes;
            }
            days.add(new Day(day,List.copyOf(tasks)));
        }
        return new Plan("RULE_FALLBACK",List.copyOf(days));
    }
}
