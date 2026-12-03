package com.example.security;
import com.example.security.ai.LangChainMestreRpgAssistant;
import com.example.security.config.MestreIaProperties;
import com.example.security.dto.response.*;
import com.example.security.exception.IaException;
import com.sun.net.httpserver.HttpServer;
import dev.langchain4j.model.chat.ChatModel;
import dev.langchain4j.model.openai.OpenAiChatModel;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.ObjectProvider;
import tools.jackson.databind.json.JsonMapper;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.*;
import java.util.*;
import java.util.concurrent.atomic.AtomicReference;
import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;
class LangChainMestreRpgTests {
    @Test void bibliotecaRealEnviaPromptsEHistoricoEmPapeisSeparados() throws Exception {
        var requestBody=new AtomicReference<String>();
        var server=HttpServer.create(new InetSocketAddress("127.0.0.1",0),0);
        server.createContext("/v1/chat/completions",exchange->{
            requestBody.set(new String(exchange.getRequestBody().readAllBytes(),StandardCharsets.UTF_8));
            byte[] data="{\"id\":\"chat-test\",\"object\":\"chat.completion\",\"created\":1,\"model\":\"guildaquest-mestre\",\"choices\":[{\"index\":0,\"message\":{\"role\":\"assistant\",\"content\":\"O guardião abre a porta. O que você faz?\"},\"finish_reason\":\"stop\"}],\"usage\":{\"prompt_tokens\":10,\"completion_tokens\":10,\"total_tokens\":20}}".getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().set("Content-Type","application/json"); exchange.sendResponseHeaders(200,data.length); exchange.getResponseBody().write(data); exchange.close();
        });
        server.start();
        try {
            var model=OpenAiChatModel.builder().apiKey("chave-falsa-de-teste").modelName("guildaquest-mestre")
                    .baseUrl("http://127.0.0.1:"+server.getAddress().getPort()+"/v1").maxRetries(0).timeout(Duration.ofSeconds(5)).build();
            @SuppressWarnings("unchecked") ObjectProvider<ChatModel> provider=mock(ObjectProvider.class); when(provider.getIfAvailable()).thenReturn(model);
            var properties=new MestreIaProperties();
            var assistant=new LangChainMestreRpgAssistant(provider,properties);
            var p=new PersonagemResponse(1L,1L,"Artemis","Mago",1,0L);
            assertThat(assistant.continuar(p,List.of(new MensagemRpgResponse("MESTRE","Você chega à torre.",Instant.now()),new MensagemRpgResponse("JOGADOR","Eu observo.",Instant.now())),"Bato à porta.")).contains("guardião");
            var body=JsonMapper.builder().build().readTree(requestBody.get()); var messages=body.path("messages");
            assertThat(messages.size()).isEqualTo(4);
            assertThat(messages.get(0).path("role").asString()).isEqualTo("system");
            assertThat(messages.get(0).path("content").asString()).contains("Artemis","Mago","Mestre da Guilda");
            assertThat(messages.get(1).path("role").asString()).isEqualTo("assistant");
            assertThat(messages.get(2).path("role").asString()).isEqualTo("user");
            assertThat(messages.get(3).path("content").asString()).contains("Bato à porta.");
            var longo=new ArrayList<MensagemRpgResponse>();
            longo.add(new MensagemRpgResponse("MESTRE","Cena antiga",Instant.now()));
            for (int i=0;i<10;i++) {
                longo.add(new MensagemRpgResponse("JOGADOR","Acao "+i+":"+"x".repeat(3500),Instant.now()));
                longo.add(new MensagemRpgResponse("MESTRE","Cena "+i+":"+"y".repeat(3500),Instant.now()));
            }
            assistant.continuar(p,longo,"Abro a porta.");
            var recente=JsonMapper.builder().build().readTree(requestBody.get()).path("messages");
            assertThat(longo).hasSize(21); // O histórico original não é alterado.
            assertThat(recente.size()).isEqualTo(6);
            assertThat(recente.get(1).path("role").asString()).isEqualTo("user");
            assertThat(recente.toString()).contains("Acao 9:","Cena 9:").doesNotContain("Cena antiga","Acao 0:");
        } finally { server.stop(0); }
    }
    @Test void faltaDeConfiguracaoNaoInventaNarracao() throws Exception {
        @SuppressWarnings("unchecked") ObjectProvider<ChatModel> provider=mock(ObjectProvider.class);
        var properties=new MestreIaProperties(); properties.setEnabled(false);
        var assistant=new LangChainMestreRpgAssistant(provider,properties);
        assertThatThrownBy(()->assistant.iniciar(new PersonagemResponse(1L,1L,"Artemis","Mago",1,0L),"Floresta"))
                .isInstanceOf(IaException.class).hasMessageContaining("configurado");
        verifyNoInteractions(provider);
    }
    @ParameterizedTest @ValueSource(ints={401,404,429,500})
    void falhasDoProvedorSaoTraduzidasSemExporCredenciais(int providerStatus) throws Exception {
        var server=HttpServer.create(new InetSocketAddress("127.0.0.1",0),0);
        server.createContext("/v1/chat/completions",exchange->{
            exchange.getRequestBody().readAllBytes();
            byte[] data="{\"error\":{\"message\":\"erro-simulado-do-provedor\",\"type\":\"test_error\",\"code\":\"test\"}}".getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().set("Content-Type","application/json"); exchange.sendResponseHeaders(providerStatus,data.length); exchange.getResponseBody().write(data); exchange.close();
        });
        server.start();
        try {
            var model=OpenAiChatModel.builder().apiKey("segredo-falso-nao-deve-aparecer").modelName("guildaquest-mestre")
                    .baseUrl("http://127.0.0.1:"+server.getAddress().getPort()+"/v1").maxRetries(0).timeout(Duration.ofSeconds(5)).build();
            @SuppressWarnings("unchecked") ObjectProvider<ChatModel> provider=mock(ObjectProvider.class); when(provider.getIfAvailable()).thenReturn(model);
            var properties=new MestreIaProperties();
            var assistant=new LangChainMestreRpgAssistant(provider,properties);
            assertThatThrownBy(()->assistant.iniciar(new PersonagemResponse(1L,1L,"Artemis","Mago",1,0L),"Floresta"))
                    .isInstanceOfSatisfying(IaException.class,error->{
                        assertThat(error.getStatus()).isEqualTo(providerStatus==500?502:503);
                        assertThat(error.getMessage()).doesNotContain("segredo-falso","erro-simulado-do-provedor");
                    });
        } finally { server.stop(0); }
    }
}
