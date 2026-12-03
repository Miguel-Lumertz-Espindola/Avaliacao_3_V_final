package com.example.security.ai;
import com.example.security.config.MestreIaProperties;
import com.example.security.dto.response.*;
import com.example.security.exception.IaException;
import dev.langchain4j.data.message.*;
import dev.langchain4j.model.chat.ChatModel;
import dev.langchain4j.model.input.PromptTemplate;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.*;
@Component
public class LangChainMestreRpgAssistant implements MestreRpgAssistant {
    private final ObjectProvider<ChatModel> models;
    private final MestreIaProperties properties;
    private final PromptTemplate sistema, abertura, continuacao;
    public LangChainMestreRpgAssistant(ObjectProvider<ChatModel> models,MestreIaProperties properties) throws IOException {
        this.models=models; this.properties=properties;
        sistema=template("mestre-sistema.st"); abertura=template("mestre-abertura.st"); continuacao=template("mestre-continuacao.st");
    }
    private PromptTemplate template(String name) throws IOException {
        try (var input=new ClassPathResource("prompts/"+name).getInputStream()) {
            return PromptTemplate.from(new String(input.readAllBytes(),StandardCharsets.UTF_8));
        }
    }
    public String iniciar(PersonagemResponse p,String tema) {
        return narrar(p,List.of(),abertura.apply(Map.of("tema",tema)).text());
    }
    public String continuar(PersonagemResponse p,List<MensagemRpgResponse> historico,String acao) {
        return narrar(p,historico,continuacao.apply(Map.of("acao",acao)).text());
    }
    private String narrar(PersonagemResponse p,List<MensagemRpgResponse> historico,String prompt) {
        if (!properties.disponivel()) throw new IaException(503,"O mestre local precisa ser configurado. Confira o Ollama.");
        var model=models.getIfAvailable();
        if (model==null) throw new IaException(503,"O mestre de RPG não está disponível nesta execução.");
        var messages=new ArrayList<ChatMessage>();
        messages.add(SystemMessage.from(sistema.apply(Map.of("nome",p.nome(),"classe",p.classe(),"nivel",p.nivel(),"experiencia",p.experiencia())).text()));
        for (var m:historicoRecente(historico)) messages.add("MESTRE".equals(m.autor()) ? AiMessage.from(m.texto()) : UserMessage.from(m.texto()));
        messages.add(UserMessage.from(prompt));
        try {
            String text=model.chat(messages).aiMessage().text();
            if (text==null || text.isBlank() || text.length()>6000) throw new IaException(502,"A IA não retornou uma narração válida. Tente novamente.");
            return text.strip();
        } catch (IaException error) { throw error; }
        catch (RuntimeException error) {
            String type=error.getClass().getSimpleName().toLowerCase(Locale.ROOT);
            boolean timeout=false, connection=false;
            for (Throwable cause=error; cause!=null; cause=cause.getCause()) {
                String name=cause.getClass().getSimpleName().toLowerCase(Locale.ROOT);
                timeout |= name.contains("timeout"); connection |= name.contains("connect");
            }
            if (timeout) throw new IaException(504,"O modelo local demorou para responder. Aguarde o carregamento do Ollama e tente novamente; sua história foi preservada.");
            if (connection) throw new IaException(503,"O Ollama não está em execução. Inicie o serviço local e tente novamente.");
            if (type.contains("notfound")) throw new IaException(503,"O modelo local não foi encontrado. Execute scripts/preparar-mestre-local.ps1.");
            if (type.contains("ratelimit")) throw new IaException(503,"O Ollama está ocupado. Aguarde alguns instantes e tente novamente.");
            if (type.contains("authentication")) throw new IaException(503,"Confira o endereço local do Ollama na configuração da aplicação.");
            throw new IaException(502,"Não foi possível consultar o Ollama. Confira se o modelo está carregado; sua história foi preservada.");
        }
    }
    // O banco mantém a conversa completa; o modelo pequeno recebe um contexto limitado.
    private List<MensagemRpgResponse> historicoRecente(List<MensagemRpgResponse> historico) {
        int size=0, start=historico.size();
        while (start>0) {
            int next=start==1 ? 0 : Math.max(0,start-2);
            int length=historico.subList(next,start).stream().mapToInt(m->m.texto().length()).sum();
            if (size+length>16000) break;
            size+=length; start=next;
        }
        return historico.subList(start,historico.size());
    }

}
