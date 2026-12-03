package com.example.security.dto.request;
import jakarta.validation.constraints.*;
import java.util.UUID;
public record IniciarAventuraRequest(@NotNull UUID requisicaoId, @PositiveOrZero long revisao,
                                    @Size(max=300) String tema) {}
