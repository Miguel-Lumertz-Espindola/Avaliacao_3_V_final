package com.example.security;
import com.example.security.config.*;
import com.example.security.service.OllamaStatusService;
import com.sun.net.httpserver.HttpServer;
import dev.langchain4j.model.chat.ChatModel;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import org.springframework.core.env.MapPropertySource;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.concurrent.atomic.AtomicReference;
import static org.assertj.core.api.Assertions.*;
class OllamaLocalTests {
    @Test void configuracaoRealUsaEndpointLocalEDescartaChaveAntiga() throws Exception {
        var authorization=new AtomicReference<String>();
        var server=HttpServer.create(new InetSocketAddress("127.0.0.1",0),0);
        server.createContext("/v1/chat/completions",e->{
            authorization.set(e.getRequestHeaders().getFirst("Authorization")); e.getRequestBody().readAllBytes();
            byte[] body="{\"id\":\"local\",\"model\":\"guildaquest-mestre\",\"choices\":[{\"index\":0,\"message\":{\"role\":\"assistant\",\"content\":\"O mestre local respondeu.\"},\"finish_reason\":\"stop\"}]}".getBytes(StandardCharsets.UTF_8);
            e.getResponseHeaders().set("Content-Type","application/json"); e.sendResponseHeaders(200,body.length); e.getResponseBody().write(body); e.close();
        }); server.start();
        try(var context=new AnnotationConfigApplicationContext()) {
            context.getEnvironment().getPropertySources().addFirst(new MapPropertySource("local-test",Map.of(
                "guildaquest.ia.base-url","http://127.0.0.1:"+server.getAddress().getPort()+"/v1/",
                "guildaquest.ia.api-key","segredo-antigo-nao-enviar")));
            context.register(OpenAiConfig.class); context.refresh();
            assertThat(context.getBean(ChatModel.class).chat("Teste")).contains("local");
            assertThat(authorization.get()).isEqualTo("Bearer ollama");
        } finally { server.stop(0); }
    }
    @ParameterizedTest @ValueSource(strings={"http://api.openai.com/v1/","https://localhost:11434/v1/","http://localhost.example.com/v1/","http://usuario@localhost:11434/v1/"})
    void enderecoForaDoOllamaLocalNaoHabilitaIntegracao(String url) {
        var properties=new MestreIaProperties(); properties.setBaseUrl(url);
        assertThat(properties.disponivel()).isFalse();
        assertThat(new OllamaStatusService(properties).status().disponivel()).isFalse();
    }
    @Test void statusConfereModeloInstaladoSemGerarNarracao() throws Exception {
        var response=new AtomicReference<>("{\"models\":[{\"name\":\"guildaquest-mestre:latest\"}]}");
        var server=HttpServer.create(new InetSocketAddress("127.0.0.1",0),0);
        server.createContext("/api/tags",e->{
            byte[] body=response.get().getBytes(StandardCharsets.UTF_8); e.sendResponseHeaders(200,body.length); e.getResponseBody().write(body); e.close();
        }); server.start();
        try {
            var properties=new MestreIaProperties(); properties.setBaseUrl("http://127.0.0.1:"+server.getAddress().getPort()+"/v1/");
            var status=new OllamaStatusService(properties);
            assertThat(status.status().disponivel()).isTrue();
            response.set("{\"models\":[{\"name\":\"outro:latest\"}]}");
            assertThat(status.status().disponivel()).isFalse();
            assertThat(status.status().mensagem()).contains("preparar-mestre-local");
            properties.setEnabled(false);
            assertThat(status.status().disponivel()).isFalse();
        } finally { server.stop(0); }
    }
    @Test void servidorDesligadoRetornaOrientacaoLocal() throws Exception {
        int port;
        try(var socket=new ServerSocket(0,0,InetAddress.getLoopbackAddress())) { port=socket.getLocalPort(); }
        var properties=new MestreIaProperties(); properties.setBaseUrl("http://127.0.0.1:"+port+"/v1/");
        var status=new OllamaStatusService(properties).status();
        assertThat(status.disponivel()).isFalse(); assertThat(status.mensagem()).contains("iniciar-ollama");
    }
}
