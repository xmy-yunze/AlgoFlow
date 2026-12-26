package cn.algoflow.coach;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.*;
import java.util.*;
@Configuration
public class WebConfiguration implements WebMvcConfigurer {
    private final String origins;
    public WebConfiguration(@Value("${coach.frontend-origins:}") String origins) { this.origins=origins; }
    @Override public void addCorsMappings(CorsRegistry registry) {
        var mapping=registry.addMapping("/api/**").allowedMethods("GET","POST","OPTIONS").allowedHeaders("Content-Type","Accept")
            .allowedOriginPatterns("http://localhost:[*]","https://localhost:[*]","http://127.0.0.1:[*]","https://127.0.0.1:[*]");
        String[] configured=Arrays.stream(origins.split(",")).map(String::trim).filter(s->!s.isEmpty()).toArray(String[]::new);
        if(configured.length>0) mapping.allowedOrigins(configured);
    }
}
