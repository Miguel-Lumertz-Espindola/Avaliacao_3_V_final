package com.example.security.dto.response;
import java.util.List;
public record AventuraRpgResponse(Long aventuraId, Long personagemId, String tema, long revisao,
                                 int turnos, int limiteTurnos, boolean gerando,
                                 List<MensagemRpgResponse> mensagens) {}
