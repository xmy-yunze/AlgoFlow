package cn.algoflow.coach;

import java.util.List;
import java.util.regex.Pattern;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;
import org.springframework.web.filter.CorsFilter;

@Configuration
public class WebConfiguration {
    // Keep LAN development limited to literal private IPv4 addresses on Vite's port.
    private static final String OCTET = "(?:25[0-5]|2[0-4][0-9]|1[0-9]{2}|[1-9]?[0-9])";
    private static final Pattern LAN = Pattern.compile("https?://(?:10[.]" + OCTET
        + "|172[.](?:1[6-9]|2[0-9]|3[01])|192[.]168)[.]" + OCTET + "[.]" + OCTET + ":5173");

    @Bean
    CorsFilter coachCorsFilter(@Value("${coach.frontend-origins:}") String origins) {
        var cors = new CorsConfiguration() {
            @Override public String checkOrigin(String origin) {
                if (origin != null && LAN.matcher(origin).matches()) return origin;
                return super.checkOrigin(origin);
            }
        };
        cors.addAllowedOrigin("https://algo-flow-mauve.vercel.app");
        for (String origin : origins.split(",")) {
            if (!origin.isBlank() && !origin.contains("*")) cors.addAllowedOrigin(origin.trim());
        }
        cors.setAllowedOriginPatterns(List.of("http://localhost:[*]", "https://localhost:[*]",
            "http://127.0.0.1:[*]", "https://127.0.0.1:[*]"));
        cors.setAllowedMethods(List.of("GET", "POST", "OPTIONS"));
        cors.setAllowedHeaders(List.of("Content-Type", "Accept"));
        cors.setAllowCredentials(false);
        var source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/api/**", cors);
        return new CorsFilter(source);
    }
}
