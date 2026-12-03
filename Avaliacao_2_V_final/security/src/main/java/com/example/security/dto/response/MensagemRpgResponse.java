package com.example.security.dto.response;
import java.time.Instant;
public record MensagemRpgResponse(String autor, String texto, Instant criadaEm) {}
