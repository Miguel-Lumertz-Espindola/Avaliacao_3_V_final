package com.example.security;

import com.example.security.ai.MestreRpgAssistant;
import com.example.security.config.*;
import com.example.security.entity.*;
import com.example.security.exception.IaException;
import com.example.security.repository.UserRepository;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.*;
import org.springframework.http.HttpMethod;
import tools.jackson.databind.*;
import java.util.*;
import java.util.concurrent.*;
import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc @ActiveProfiles("test")
class MestreRpgIntegrationTests {
    @Autowired MockMvc mvc; @Autowired ObjectMapper json; @Autowired JdbcTemplate jdbc;
    @Autowired UserRepository users; @Autowired PasswordEncoder encoder; @Autowired TokenConfig tokens;
    @Autowired MestreIaProperties properties;
    @MockitoBean MestreRpgAssistant assistant;
    String token,other,admin; long personagem;
    @BeforeEach void setup() throws Exception {
        assertThat(jdbc.queryForObject("select current_database()",String.class)).endsWith("_tests");
        jdbc.execute("TRUNCATE users,jogadores,personagens,itens,missoes,conquistas RESTART IDENTITY CASCADE");
        token=account("jogador@rpg.test",Role.JOGADOR); other=account("outro@rpg.test",Role.JOGADOR); admin=account("admin@rpg.test",Role.ADMIN);
        call("POST","/jogadores",token,Map.of("nome","Jogador"),201);
        personagem=call("POST","/personagens",token,Map.of("nome","Artemis","classe","Mago"),201).path("id").asLong();
        when(assistant.iniciar(any(),anyString())).thenReturn("Você chega às ruínas. Uma luz brilha atrás do portão. O que você faz?");
        when(assistant.continuar(any(),anyList(),anyString())).thenReturn("O guardião responde ao seu chamado. Uma passagem se abre. Como você prossegue?");
    }
    String account(String email,Role role) {
        var user=new User(); user.setName(email); user.setEmail(email); user.setRole(role); user.setPassword(encoder.encode("Senha123!"));
        return tokens.generateToken(users.saveAndFlush(user));
    }
    JsonNode call(String method,String path,String auth,Object body,int status) throws Exception {
        var request=request(HttpMethod.valueOf(method),path);
        if(auth!=null) request.header("Authorization","Bearer "+auth);
        if(body!=null) request.contentType("application/json").content(json.writeValueAsString(body));
        var response=mvc.perform(request).andExpect(status().is(status)).andReturn().getResponse().getContentAsString();
        return response.isBlank() ? json.createObjectNode() : json.readTree(response);
    }
    String url(String suffix) { return "/ia/mestre/personagens/"+personagem+"/"+suffix; }
    Map<String,Object> start(UUID id,long revision) { return Map.of("requisicaoId",id,"revisao",revision,"tema","Mistério nas ruínas"); }
    Map<String,Object> action(UUID id,long revision,String text) { return Map.of("requisicaoId",id,"revisao",revision,"acao",text); }
    JsonNode begin() throws Exception { return call("POST",url("iniciar"),token,start(UUID.randomUUID(),0),200); }

    @Test void autenticacaoPosseEHistoricoPorConta() throws Exception {
        call("GET","/ia/mestre/status",null,null,401);
        call("GET",url("aventura"),other,null,403);
        call("POST",url("iniciar"),other,start(UUID.randomUUID(),0),403);
        var empty=call("GET",url("aventura"),token,null,200); assertThat(empty.path("mensagens").size()).isZero();
        begin(); assertThat(call("GET",url("aventura"),token,null,200).path("mensagens").size()).isEqualTo(1);
        // ADMIN pode consultar o personagem, mas sua conversa é separada da conta do jogador.
        assertThat(call("GET",url("aventura"),admin,null,200).path("mensagens").size()).isZero();
    }
    @Test void narracaoAcoesHistoricoPersistidoEDadosDoJogoPreservados() throws Exception {
        var opening=begin(); assertThat(opening.path("revisao").asLong()).isEqualTo(1);
        var story=call("POST",url("acoes"),token,action(UUID.randomUUID(),1,"Eu chamo o guardião."),200);
        assertThat(story.path("turnos").asInt()).isEqualTo(1); assertThat(story.path("mensagens").size()).isEqualTo(3);
        assertThat(story.path("mensagens").get(1).path("autor").asString()).isEqualTo("JOGADOR");
        assertThat(story.path("mensagens").get(2).path("autor").asString()).isEqualTo("MESTRE");
        verify(assistant).continuar(argThat(p->p.nome().equals("Artemis")),argThat(h->h.size()==1 && h.getFirst().autor().equals("MESTRE")),eq("Eu chamo o guardião."));
        assertThat(call("GET",url("aventura"),token,null,200)).isEqualTo(story);
        assertThat(jdbc.queryForObject("select experiencia from personagens where id=?",Long.class,personagem)).isZero();
        assertThat(jdbc.queryForObject("select count(*) from mensagens_rpg",Integer.class)).isEqualTo(3);
    }
    @Test void repeticaoDaRequisicaoNaoDuplicaCustoNemHistoricoERevisaoAntigaERejeitada() throws Exception {
        var id=UUID.randomUUID(); var body=start(id,0);
        var first=call("POST",url("iniciar"),token,body,200);
        assertThat(call("POST",url("iniciar"),token,body,200)).isEqualTo(first);
        verify(assistant,times(1)).iniciar(any(),anyString());
        call("POST",url("acoes"),token,action(UUID.randomUUID(),0,"Observo."),409);
        verify(assistant,never()).continuar(any(),anyList(),anyString());
    }
    @Test void falhaDaIaPreservaHistoriaELiberaNovaTentativaComMesmoId() throws Exception {
        begin(); var id=UUID.randomUUID(); var body=action(id,1,"Abro a porta.");
        when(assistant.continuar(any(),anyList(),anyString())).thenThrow(new IaException(503,"Limite da API."));
        call("POST",url("acoes"),token,body,503);
        var state=call("GET",url("aventura"),token,null,200);
        assertThat(state.path("gerando").asBoolean()).isFalse(); assertThat(state.path("revisao").asLong()).isEqualTo(1);
        assertThat(state.path("mensagens").size()).isEqualTo(1);
        doReturn("A porta se abre. O que você faz?").when(assistant).continuar(any(),anyList(),anyString());
        assertThat(call("POST",url("acoes"),token,body,200).path("mensagens").size()).isEqualTo(3);
    }
    @Test void reinicioSoSubstituiHistoricoDepoisDaResposta() throws Exception {
        begin(); when(assistant.iniciar(any(),anyString())).thenThrow(new IaException(502,"Falha temporária."));
        call("POST",url("iniciar"),token,start(UUID.randomUUID(),1),502);
        assertThat(call("GET",url("aventura"),token,null,200).path("mensagens").size()).isEqualTo(1);
        doReturn("Uma nova história começa no porto. O que você faz?").when(assistant).iniciar(any(),anyString());
        var restarted=call("POST",url("iniciar"),token,start(UUID.randomUUID(),1),200);
        assertThat(restarted.path("mensagens").size()).isEqualTo(1); assertThat(restarted.path("revisao").asLong()).isEqualTo(2);
        assertThat(restarted.path("mensagens").get(0).path("texto").asString()).contains("porto");
    }
    @Test void validacoesLimiteDeTurnosEExclusaoEmCascata() throws Exception {
        call("POST",url("iniciar"),token,Map.of("revisao",0),400);
        call("POST",url("acoes"),token,action(UUID.randomUUID(),0," "),400);
        call("POST",url("acoes"),token,action(UUID.randomUUID(),0,"x".repeat(1001)),400);
        call("POST",url("acoes"),token,action(UUID.randomUUID(),0,"Observo."),409);
        begin();
        for(int i=1;i<=20;i++) call("POST",url("acoes"),token,action(UUID.randomUUID(),i,"Continuo explorando."),200);
        call("POST",url("acoes"),token,action(UUID.randomUUID(),21,"Continuo."),409);
        assertThat(call("GET",url("aventura"),token,null,200).path("mensagens").size()).isEqualTo(41);
        call("DELETE","/personagens/"+personagem,token,null,204);
        assertThat(jdbc.queryForObject("select count(*) from aventuras_rpg",Integer.class)).isZero();
        assertThat(jdbc.queryForObject("select count(*) from mensagens_rpg",Integer.class)).isZero();
    }
    @Test void configuracaoSemChaveNaoExigeIaParaUsarOutrasRotas() throws Exception {
        properties.setEnabled(false);
        try {
            var status=call("GET","/ia/mestre/status",token,null,200);
            assertThat(status.path("disponivel").asBoolean()).isFalse(); assertThat(status.toString()).doesNotContain("chave-falsa");
            call("POST",url("iniciar"),token,start(UUID.randomUUID(),0),503);
            call("GET","/personagens/"+personagem,token,null,200); verifyNoInteractions(assistant);
        } finally { properties.setEnabled(true); }
    }
    @Test void geracaoConcorrenteNaoSeguraTransacaoDaRedeENaoDuplicaTurno() throws Exception {
        var entered=new CountDownLatch(1); var release=new CountDownLatch(1);
        when(assistant.iniciar(any(),anyString())).thenAnswer(invocation->{ entered.countDown(); assertThat(release.await(10,TimeUnit.SECONDS)).isTrue(); return "Você chega à torre. O que faz?"; });
        var pool=Executors.newSingleThreadExecutor();
        try {
            var future=pool.submit(()->call("POST",url("iniciar"),token,start(UUID.randomUUID(),0),200));
            assertThat(entered.await(5,TimeUnit.SECONDS)).isTrue();
            assertThat(call("GET",url("aventura"),token,null,200).path("gerando").asBoolean()).isTrue();
            call("POST",url("iniciar"),token,start(UUID.randomUUID(),0),409);
            release.countDown(); assertThat(future.get(10,TimeUnit.SECONDS).path("mensagens").size()).isEqualTo(1);
            verify(assistant,times(1)).iniciar(any(),anyString());
        } finally { release.countDown(); pool.shutdownNow(); }
    }
}
