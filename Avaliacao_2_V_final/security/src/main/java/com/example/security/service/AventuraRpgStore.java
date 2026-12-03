package com.example.security.service;
import com.example.security.dto.response.*;
import com.example.security.entity.*;
import com.example.security.exception.BusinessException;
import com.example.security.repository.*;
import jakarta.persistence.EntityManager;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.time.Instant;
import java.util.*;
@Service @RequiredArgsConstructor
public class AventuraRpgStore {
    public static final int LIMITE_TURNOS=20;
    private final AventuraRpgRepository aventuras;
    private final MensagemRpgRepository mensagens;
    private final EntityManager entities;
    public record Reserva(Long aventuraId,Long userId,PersonagemResponse personagem,String requisicaoId,
                          boolean inicio,String tema,String acao,boolean repetida,List<MensagemRpgResponse> historico) {}
    private boolean ocupada(AventuraRpg a) {
        return a.isGerando() && a.getGeracaoIniciadaEm()!=null && a.getGeracaoIniciadaEm().isAfter(Instant.now().minusSeconds(300));
    }
    @Transactional(readOnly=true)
    public AventuraRpgResponse consultar(Long userId,Long personagemId) {
        return aventuras.findByUsuarioIdAndPersonagemId(userId,personagemId).map(this::resposta)
                .orElse(new AventuraRpgResponse(null,personagemId,"",0,0,LIMITE_TURNOS,false,List.of()));
    }
    private List<MensagemRpgResponse> historico(Long id) {
        return mensagens.findByAventuraIdOrderByOrdemAsc(id).stream()
                .map(m->new MensagemRpgResponse(m.getAutor(),m.getTexto(),m.getCriadaEm())).toList();
    }
    private AventuraRpgResponse resposta(AventuraRpg a) {
        return new AventuraRpgResponse(a.getId(),a.getPersonagem().getId(),a.getTema(),a.getRevisao(),a.getTurnos(),LIMITE_TURNOS,ocupada(a),historico(a.getId()));
    }
    @Transactional
    public Reserva reservar(Long userId,PersonagemResponse p,UUID id,long revisao,boolean inicio,String tema,String acao) {
        var a=aventuras.bloquear(userId,p.id()).orElseGet(()->{
            if (!inicio) throw new BusinessException("Inicie uma aventura antes de enviar sua ação.");
            var nova=new AventuraRpg(); nova.setUsuario(entities.getReference(User.class,userId));
            nova.setPersonagem(entities.getReference(Personagem.class,p.id())); return aventuras.saveAndFlush(nova);
        });
        if (id.toString().equals(a.getUltimaRequisicaoId())) return new Reserva(a.getId(),userId,p,id.toString(),inicio,tema,acao,true,List.of());
        if (ocupada(a)) throw new BusinessException("O mestre já está narrando para este personagem. Aguarde e atualize a conversa.");
        if (a.getRevisao()!=revisao) throw new BusinessException("A conversa foi atualizada em outra aba. Atualize antes de continuar.");
        if (!inicio && (a.getRevisao()==0 || a.getTurnos()>=LIMITE_TURNOS)) throw new BusinessException("Inicie uma nova aventura para continuar narrando.");
        var historia=inicio ? List.<MensagemRpgResponse>of() : historico(a.getId());
        a.setGerando(true); a.setOperacaoId(id.toString()); a.setGeracaoIniciadaEm(Instant.now());
        aventuras.saveAndFlush(a);
        return new Reserva(a.getId(),userId,p,id.toString(),inicio,tema,acao,false,historia);
    }
    @Transactional
    public AventuraRpgResponse concluir(Reserva r,String texto) {
        var a=aventuras.bloquear(r.userId(),r.personagem().id()).orElseThrow(()->new BusinessException("A aventura não está mais disponível."));
        if (!a.isGerando() || !r.requisicaoId().equals(a.getOperacaoId())) throw new BusinessException("A geração anterior foi substituída. Atualize a conversa.");
        int ordem;
        if (r.inicio()) { mensagens.apagarHistorico(a.getId()); a.setTema(r.tema()); a.setTurnos(0); ordem=1; }
        else { ordem=r.historico().size()+1; salvar(a,ordem++,"JOGADOR",r.acao()); a.setTurnos(a.getTurnos()+1); }
        salvar(a,ordem,"MESTRE",texto);
        a.setRevisao(a.getRevisao()+1); a.setGerando(false); a.setOperacaoId(null); a.setGeracaoIniciadaEm(null);
        a.setUltimaRequisicaoId(r.requisicaoId()); a.setAtualizadaEm(Instant.now()); aventuras.saveAndFlush(a);
        return resposta(a);
    }
    private void salvar(AventuraRpg a,int ordem,String autor,String texto) {
        var m=new MensagemRpg(); m.setAventura(a); m.setOrdem(ordem); m.setAutor(autor); m.setTexto(texto); mensagens.saveAndFlush(m);
    }
    @Transactional
    public void liberar(Reserva r) {
        aventuras.bloquear(r.userId(),r.personagem().id()).ifPresent(a->{
            if (r.requisicaoId().equals(a.getOperacaoId())) { a.setGerando(false); a.setOperacaoId(null); a.setGeracaoIniciadaEm(null); }
        });
    }
}
