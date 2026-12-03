package com.example.security.service;
import com.example.security.ai.MestreRpgAssistant;
import com.example.security.config.MestreIaProperties;
import com.example.security.dto.request.*;
import com.example.security.dto.response.*;
import com.example.security.exception.IaException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import java.util.UUID;
import java.util.concurrent.Semaphore;
@Service @RequiredArgsConstructor
public class MestreRpgService {
    private final AcessoService acesso;
    private final PersonagemService personagens;
    private final AventuraRpgStore store;
    private final MestreRpgAssistant assistant;
    private final MestreIaProperties properties;
    private final OllamaStatusService ollama;
    private final Semaphore geracoes=new Semaphore(2);
    public MestreIaStatusResponse status() {
        return ollama.status();
    }
    public AventuraRpgResponse consultar(Long id) {
        personagens.buscar(id); return store.consultar(acesso.usuario().getId(),id);
    }
    public AventuraRpgResponse iniciar(Long id,IniciarAventuraRequest request) {
        String tema=request.tema()==null || request.tema().isBlank() ? "Fantasia medieval e exploração" : request.tema().strip();
        return executar(id,request.requisicaoId(),request.revisao(),true,tema,"");
    }
    public AventuraRpgResponse agir(Long id,AcaoRpgRequest request) {
        return executar(id,request.requisicaoId(),request.revisao(),false,"",request.acao().strip());
    }
    private AventuraRpgResponse executar(Long id,UUID requestId,long revisao,boolean inicio,String tema,String acao) {
        var p=personagens.buscar(id); var userId=acesso.usuario().getId();
        if (!properties.disponivel()) throw new IaException(503,"A IA local está desativada ou a configuração do Ollama precisa ser conferida.");
        if (!geracoes.tryAcquire()) throw new IaException(429,"O mestre está atendendo outras mesas. Aguarde alguns instantes e tente novamente.");
        AventuraRpgStore.Reserva reserva=null;
        try {
            reserva=store.reservar(userId,p,requestId,revisao,inicio,tema,acao);
            if (reserva.repetida()) return store.consultar(userId,id);
            String resposta=inicio ? assistant.iniciar(p,tema) : assistant.continuar(p,reserva.historico(),acao);
            if (resposta==null || resposta.isBlank() || resposta.length()>6000) throw new IaException(502,"O mestre não retornou uma narração válida. Tente novamente.");
            return store.concluir(reserva,resposta.strip());
        } catch (RuntimeException error) {
            if (reserva!=null && !reserva.repetida()) store.liberar(reserva);
            throw error;
        } finally { geracoes.release(); }
    }
}
