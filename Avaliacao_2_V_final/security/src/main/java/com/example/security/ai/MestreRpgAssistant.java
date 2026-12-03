package com.example.security.ai;
import com.example.security.dto.response.*;
import java.util.List;
public interface MestreRpgAssistant {
    String iniciar(PersonagemResponse personagem,String tema);
    String continuar(PersonagemResponse personagem,List<MensagemRpgResponse> historico,String acao);
}
