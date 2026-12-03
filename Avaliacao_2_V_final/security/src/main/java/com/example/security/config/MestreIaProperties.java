package com.example.security.config;
import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;
import java.net.URI;
@Getter @Setter @ConfigurationProperties(prefix="guildaquest.ia")
public class MestreIaProperties {
    private boolean enabled = true;
    private boolean autoStart = true;
    private String executable = "";
    private String baseUrl = "http://127.0.0.1:11434/v1/";
    private String model = "guildaquest-mestre";
    public boolean disponivel() {
        if (!enabled || model == null || model.isBlank()) return false;
        try {
            var uri=URI.create(baseUrl);
            return "http".equals(uri.getScheme()) && uri.getUserInfo()==null
                && java.util.Set.of("localhost","127.0.0.1","[::1]","::1").contains(uri.getHost())
                && ("/v1".equals(uri.getPath()) || "/v1/".equals(uri.getPath()))
                && uri.getQuery()==null && uri.getFragment()==null;
        } catch (RuntimeException error) { return false; }
    }
    public URI modelosUri() { return URI.create(baseUrl).resolve("/api/tags"); }
}
