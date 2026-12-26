package cn.algoflow.coach;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import java.nio.file.Path;
import java.io.IOException;
import java.util.*;
import static cn.algoflow.coach.Models.*;
@Component
public class Catalog {
    private final Map<String, Problem> problems;
    private final Map<String, String> names;
    public Catalog(ObjectMapper mapper, @Value("${coach.catalog-path}") String path) throws IOException {
        List<Problem> rows = mapper.readValue(Path.of(path).toFile(), new TypeReference<>() {});
        Map<String, Problem> index = new LinkedHashMap<>();
        for (Problem p : rows) {
            if (p.id() == null || p.topicIds() == null || p.leafTopicIds() == null || index.put(p.id(), p) != null)
                throw new IOException("题库结构无效或 id 重复");
        }
        if (index.isEmpty()) throw new IOException("题库为空");
        problems = Collections.unmodifiableMap(index);
        try (var in = Catalog.class.getResourceAsStream("/topic-names.json")) {
            names = Map.copyOf(mapper.readValue(in, new TypeReference<Map<String,String>>() {}));
        }
    }
    public Collection<Problem> all() { return problems.values(); }
    public Problem get(String id) { return problems.get(id); }
    public String name(String id) { return names.getOrDefault(id, id); }
}
