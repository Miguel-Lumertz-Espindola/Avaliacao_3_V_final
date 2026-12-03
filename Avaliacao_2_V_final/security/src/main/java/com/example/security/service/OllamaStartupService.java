package com.example.security.service;

import com.example.security.config.MestreIaProperties;
import jakarta.annotation.PreDestroy;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Service;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import java.net.URI;
import java.net.http.*;
import java.nio.file.*;
import java.time.*;
import java.util.*;

@Service @RequiredArgsConstructor @Slf4j
public class OllamaStartupService implements ApplicationRunner {
    private final MestreIaProperties properties;
    private final HttpClient client=HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(1)).build();
    private Process ownedProcess;

    @Override public void run(ApplicationArguments args) {
        if (!properties.disponivel() || !properties.isAutoStart()) return;
        try {
            if (modelos()==null) {
                String executable=executavel();
                var logs=Path.of(System.getProperty("user.home"),".ollama","guildaquest-logs");
                Files.createDirectories(logs);
                var process=new ProcessBuilder(executable,"serve")
                    .redirectOutput(ProcessBuilder.Redirect.appendTo(logs.resolve("out.log").toFile()))
                    .redirectError(ProcessBuilder.Redirect.appendTo(logs.resolve("err.log").toFile()));
                var uri=URI.create(properties.getBaseUrl());
                process.environment().put("OLLAMA_HOST",uri.getHost()+":"+(uri.getPort()<0?80:uri.getPort()));
                process.environment().put("OLLAMA_NUM_PARALLEL","1");
                process.environment().put("OLLAMA_NO_CLOUD","1");
                ownedProcess=process.start();
                var deadline=Instant.now().plusSeconds(30);
                while (Instant.now().isBefore(deadline) && modelos()==null && ownedProcess.isAlive())
                    Thread.sleep(300);
            }
            prepararAliasSeNecessario();
        } catch (InterruptedException error) {
            Thread.currentThread().interrupt();
        } catch (Exception error) {
            // A indisponibilidade da IA não impede login e uso das outras áreas.
            log.warn("Ollama local não iniciou automaticamente ({}). Confira a instalação e .ollama/guildaquest-logs.",error.getClass().getSimpleName());
        }
    }

    private String executavel() {
        if (properties.getExecutable()!=null && !properties.getExecutable().isBlank()) return properties.getExecutable();
        if (System.getProperty("os.name").toLowerCase(Locale.ROOT).contains("win")) {
            var local=Path.of(System.getProperty("user.home"),"AppData","Local","Programs","Ollama","ollama.exe");
            if (Files.isRegularFile(local)) return local.toString();
        }
        return "ollama";
    }

    private JsonNode modelos() throws InterruptedException {
        try {
            var request=HttpRequest.newBuilder(properties.modelosUri()).timeout(Duration.ofSeconds(2)).GET().build();
            var response=client.send(request,HttpResponse.BodyHandlers.ofString());
            return response.statusCode()==200 ? JsonMapper.builder().build().readTree(response.body()).path("models") : null;
        } catch (InterruptedException error) { throw error; }
        catch (Exception error) { return null; }
    }

    private void prepararAliasSeNecessario() throws Exception {
        if (!Set.of("guildaquest-mestre","guildaquest-mestre:latest").contains(properties.getModel())) return;
        var models=modelos();
        if (models==null) return;
        boolean base=false;
        for (var model:models) {
            String name=model.path("name").asString();
            if (name.equals("guildaquest-mestre") || name.equals("guildaquest-mestre:latest")) return;
            if (name.equals("qwen2.5:3b")) base=true;
        }
        if (!base) return; // Nunca baixa pesos automaticamente durante a inicialização do site.
        var json=JsonMapper.builder().build();
        String body=json.writeValueAsString(Map.of("model","guildaquest-mestre","from","qwen2.5:3b",
            "stream",false,"parameters",Map.of("num_ctx",8192,"num_predict",500,"temperature",0.8)));
        var request=HttpRequest.newBuilder(properties.modelosUri().resolve("/api/create"))
            .timeout(Duration.ofSeconds(20)).header("Content-Type","application/json")
            .POST(HttpRequest.BodyPublishers.ofString(body)).build();
        var response=client.send(request,HttpResponse.BodyHandlers.ofString());
        if (response.statusCode()!=200 || json.readTree(response.body()).has("error"))
            log.warn("Ollama respondeu, mas o modelo do mestre precisa ser preparado com scripts/preparar-mestre-local.ps1.");
    }

    @PreDestroy public void encerrar() {
        if (ownedProcess!=null && ownedProcess.isAlive()) {
            ownedProcess.descendants().forEach(ProcessHandle::destroy);
            ownedProcess.destroy();
        }
    }
}
