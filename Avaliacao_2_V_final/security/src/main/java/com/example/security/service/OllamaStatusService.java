package com.example.security.service;
import com.example.security.config.MestreIaProperties;
import com.example.security.dto.response.MestreIaStatusResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import tools.jackson.databind.json.JsonMapper;
import java.net.http.*;
import java.time.Duration;
@Service @RequiredArgsConstructor
public class OllamaStatusService {
    private final MestreIaProperties properties;
    private final HttpClient client=HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(2)).build();
    public MestreIaStatusResponse status() {
        if (!properties.disponivel()) return resposta(false,"A IA local está desativada ou a configuração do Ollama precisa ser conferida.");
        try {
            var request=HttpRequest.newBuilder(properties.modelosUri()).timeout(Duration.ofSeconds(3)).GET().build();
            var response=client.send(request,HttpResponse.BodyHandlers.ofString());
            if(response.statusCode()!=200) return resposta(false,"Não foi possível consultar os modelos do Ollama. Confira o serviço local.");
            var models=JsonMapper.builder().build().readTree(response.body()).path("models");
            String expected=normalizar(properties.getModel());
            for (var model:models) if (expected.equals(normalizar(model.path("name").asString())))
                return resposta(true,"O mestre local está pronto para narrar sua aventura.");
            return resposta(false,"O modelo do mestre ainda não está instalado. Execute scripts/preparar-mestre-local.ps1 na pasta do projeto.");
        } catch (InterruptedException error) {
            Thread.currentThread().interrupt(); return resposta(false,"A consulta ao Ollama foi interrompida. Tente atualizar a conversa.");
        } catch (Exception error) {
            return resposta(false,"O Ollama não está em execução. Execute scripts/iniciar-ollama.ps1 e clique em Atualizar conversa.");
        }
    }
    private String normalizar(String model) { return model.contains(":") ? model : model+":latest"; }
    private MestreIaStatusResponse resposta(boolean available,String text) {
        return new MestreIaStatusResponse(available,text,1000,AventuraRpgStore.LIMITE_TURNOS);
    }
}
