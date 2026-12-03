package com.example.security;
import com.example.security.config.MestreIaProperties;
import com.example.security.service.OllamaStartupService;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.atomic.*;
import static org.assertj.core.api.Assertions.*;
class OllamaStartupTests {
    @Test void reutilizaServicoExistenteEPreparaAliasComModeloJaBaixado() throws Exception {
        var body=new AtomicReference<String>(); var created=new AtomicBoolean();
        var server=HttpServer.create(new InetSocketAddress("127.0.0.1",0),0);
        server.createContext("/api/tags",e->{
            byte[] data=(created.get()?"{\"models\":[{\"name\":\"guildaquest-mestre:latest\"}]}":"{\"models\":[{\"name\":\"qwen2.5:3b\"}]}").getBytes(StandardCharsets.UTF_8);
            e.sendResponseHeaders(200,data.length); e.getResponseBody().write(data); e.close();
        });
        server.createContext("/api/create",e->{
            body.set(new String(e.getRequestBody().readAllBytes(),StandardCharsets.UTF_8)); created.set(true);
            byte[] data="{\"status\":\"success\"}".getBytes(StandardCharsets.UTF_8);
            e.sendResponseHeaders(200,data.length);e.getResponseBody().write(data);e.close();
        }); server.start();
        try {
            var properties=new MestreIaProperties(); properties.setBaseUrl("http://127.0.0.1:"+server.getAddress().getPort()+"/v1/");
            properties.setExecutable("executavel-inexistente-nao-deve-ser-usado");
            var service=new OllamaStartupService(properties); service.run(null);
            var json=JsonMapper.builder().build().readTree(body.get());
            assertThat(json.path("model").asString()).isEqualTo("guildaquest-mestre");
            assertThat(json.path("from").asString()).isEqualTo("qwen2.5:3b");
            assertThat(json.path("parameters").path("num_ctx").asInt()).isEqualTo(8192);
            assertThat(json.path("stream").asBoolean()).isFalse();
            body.set(null); service.run(null); assertThat(body.get()).isNull();
            service.encerrar(); // Serviço já aberto pelo usuário não pertence à aplicação.
            assertThat(new com.example.security.service.OllamaStatusService(properties).status().disponivel()).isTrue();
        } finally { server.stop(0); }
    }
    @Test void opcaoDesativadaNaoIniciaServicoNemConsultaRede() throws Exception {
        var calls=new AtomicInteger();
        var server=HttpServer.create(new InetSocketAddress("127.0.0.1",0),0);
        server.createContext("/api/tags",e->{ calls.incrementAndGet(); e.sendResponseHeaders(500,-1); e.close(); });
        server.start();
        try {
            var properties=new MestreIaProperties(); properties.setAutoStart(false);
            properties.setBaseUrl("http://127.0.0.1:"+server.getAddress().getPort()+"/v1/");
            properties.setExecutable("executavel-inexistente");
            new OllamaStartupService(properties).run(null);
            assertThat(calls.get()).isZero();
        } finally { server.stop(0); }
    }
}
