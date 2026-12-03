package com.example.security.controller;
import com.example.security.dto.request.*;
import com.example.security.dto.response.*;
import com.example.security.service.MestreRpgService;
import io.swagger.v3.oas.annotations.*;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Positive;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;
@RestController @RequestMapping("/ia/mestre") @RequiredArgsConstructor
@Tag(name="Mestre de RPG com IA") @SecurityRequirement(name="bearerAuth")
public class MestreRpgController {
    private final MestreRpgService service;
    @GetMapping("/status") @Operation(summary="Consulta a disponibilidade da integração sem expor a chave")
    public MestreIaStatusResponse status() { return service.status(); }
    @GetMapping("/personagens/{id}/aventura") @Operation(summary="Recupera a aventura desta conta com o personagem")
    public AventuraRpgResponse consultar(@PathVariable @Positive Long id) { return service.consultar(id); }
    @PostMapping("/personagens/{id}/iniciar") @Operation(summary="Inicia uma nova aventura; substitui o histórico somente após a IA responder")
    public AventuraRpgResponse iniciar(@PathVariable @Positive Long id,@Valid @RequestBody IniciarAventuraRequest request) { return service.iniciar(id,request); }
    @PostMapping("/personagens/{id}/acoes") @Operation(summary="Envia a ação do jogador e recebe a próxima narração")
    public AventuraRpgResponse agir(@PathVariable @Positive Long id,@Valid @RequestBody AcaoRpgRequest request) { return service.agir(id,request); }
}
