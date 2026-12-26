package cn.algoflow.coach;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.bind.annotation.*;
import java.util.Map;
import static cn.algoflow.coach.Models.*;
@RestController
@RequestMapping("/api")
public class CoachController {
    private final CoachService service;
    private final boolean mock, modelConfigured;
    public CoachController(CoachService service, @Value("${coach.mock}") boolean mock,
        @Value("${coach.model-configured}") boolean modelConfigured) {
        this.service=service; this.mock=mock; this.modelConfigured=modelConfigured;
    }
    @GetMapping("/health") public Map<String,Object> health() {
        return Map.of("status","UP","modelConfigured",modelConfigured,"mock",mock);
    }
    @PostMapping("/coach/analysis") public Analysis analysis(@Valid @RequestBody Request r) { return service.analysis(r); }
    @PostMapping("/coach/recommend") public Recommendation recommend(@Valid @RequestBody Request r) { return service.recommend(r); }
    @PostMapping("/coach/review-plan") public Plan plan(@Valid @RequestBody Request r) { return service.plan(r); }
}
