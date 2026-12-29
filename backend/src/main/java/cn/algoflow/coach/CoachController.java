package cn.algoflow.coach;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.*;
import java.util.Map;
import static cn.algoflow.coach.Models.*;
@RestController
@RequestMapping("/api")
public class CoachController {
    private final CoachModel service;
    public CoachController(CoachModel service) { this.service = service; }
    @GetMapping("/health") public Map<String,Object> health() {
        return Map.of("status","UP","modelConfigured",service.configured(),"mock",service.mock());
    }
    @PostMapping("/coach/analysis") public Analysis analysis(@Valid @RequestBody Request r) { return service.analysis(r); }
    @PostMapping("/coach/recommend") public Recommendation recommend(@Valid @RequestBody Request r) { return service.recommend(r); }
    @PostMapping("/coach/review-plan") public Plan plan(@Valid @RequestBody Request r) { return service.plan(r); }
    @PostMapping("/coach/chat") public ChatReply chat(@Valid @RequestBody ChatRequest r) { return service.chat(r); }
}
