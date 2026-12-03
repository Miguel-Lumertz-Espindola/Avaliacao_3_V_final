package com.example.security.dto.request;
import jakarta.validation.constraints.*;
import java.util.UUID;
public record AcaoRpgRequest(@NotNull UUID requisicaoId, @PositiveOrZero long revisao,
                            @NotBlank @Size(max=1000) String acao) {}
