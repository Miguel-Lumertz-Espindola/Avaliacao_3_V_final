# Mestre de RPG local com Ollama

O Mestre da Guilda é um assistente conversacional que narra uma aventura e responde às ações escritas pelo jogador. Ele fica na página inicial, imediatamente abaixo do banner do personagem animado.

## Como ativar no computador

1. Instale o [Ollama para Windows](https://ollama.com/download/windows).
2. Abra um PowerShell na pasta `security` (a mesma que contém `pom.xml`) e execute:

```powershell
powershell -ExecutionPolicy Bypass -File .\scripts\preparar-mestre-local.ps1
```

O script inicia o serviço local, baixa `qwen2.5:3b` (aproximadamente 1,9 GB) e cria o modelo `guildaquest-mestre` com contexto de 8.192 tokens. É necessário internet para instalar e baixar o modelo. Depois disso, a narração acontece no notebook, sem cobrança por chamadas à OpenAI e sem chave de API.

3. Use Java 21 e execute `SecurityApplication` no IntelliJ com o PostgreSQL configurado.
4. Abra `http://localhost:8080/`, atualize com **Ctrl + F5**, entre na conta e clique em **Começar aventura** abaixo do personagem animado.

Neste computador, o Ollama e o modelo já foram preparados. **Execute `SecurityApplication`: o backend inicia o Ollama automaticamente.** O modelo do mestre é preparado a partir do Qwen já instalado quando necessário. Nenhum download de pesos acontece nessa inicialização. Como alternativa manual, abra **Iniciar_Mestre_Local.cmd** na pasta principal ou, na pasta `security`, execute:

```powershell
powershell -ExecutionPolicy Bypass -File .\scripts\iniciar-ollama.ps1
```

Se o Ollama já estiver aberto, o backend e o script reutilizam esse serviço. O backend encerra somente o processo que ele próprio iniciou, ao fechar a aplicação. Para usar apenas a inicialização manual, configure `guildaquest.ia.auto-start=false`. O executável pode ser definido por `guildaquest.ia.executable` quando a instalação usa outra pasta. Os logs da partida automática ficam em `.ollama/guildaquest-logs`, dentro da pasta do usuário. Não é preciso baixar o modelo novamente. **Atualizar conversa** verifica o serviço novamente sem gerar uma narração.

Configuração padrão no backend:

```properties
guildaquest.ia.enabled=true
guildaquest.ia.auto-start=true
guildaquest.ia.base-url=${OLLAMA_BASE_URL:http://127.0.0.1:11434/v1/}
guildaquest.ia.model=${OLLAMA_MODEL:guildaquest-mestre}
```

O endereço deve ser HTTP local (`localhost`, `127.0.0.1` ou `::1`), com caminho `/v1/`. Para outro modelo local já instalado, configure `OLLAMA_MODEL`. Se houver valores antigos de `guildaquest.ia.model` ou `guildaquest.ia.base-url` em `application-local.properties` ou na execução do IntelliJ, atualize-os. A propriedade antiga `guildaquest.ia.api-key` e a variável `OPENAI_API_KEY` não são utilizadas. Preserve as configurações existentes de banco e JWT.

Para desativar a geração, defina `guildaquest.ia.enabled=false`. O restante do sistema continua disponível com o Ollama desligado. O histórico já salvo permanece legível.

## Como jogar a aventura

1. Crie seu perfil em Jogadores e um personagem, caso ainda não possua.
2. Na Visão geral, localize **Mestre da Guilda** abaixo do personagem animado.
3. Escolha o personagem da mesa.
4. Opcionalmente, abra **Tema para uma nova aventura** e descreva o cenário: por exemplo, “um mistério nas ruínas da floresta”.
5. Clique em **Começar aventura**. O mestre narra a cena inicial e pergunta o que seu personagem faz.
6. Escreva uma ação em **O que seu personagem faz?** e clique em **Enviar ação**. Também é possível usar `Ctrl + Enter`.
7. Leia as consequências e continue escolhendo os próximos passos.
8. Para recomeçar, clique em **Nova aventura** e confirme. O histórico anterior só é substituído depois de uma nova narração recebida com sucesso.

Exemplo de ação: “Eu examino as marcas na pedra, guardo a espada e pergunto ao guardião o que há do outro lado.”

Cada conversa aceita até **20 ações** do jogador, além da cena de abertura. O texto de uma ação tem limite de **1.000 caracteres**, e o tema de uma nova história tem limite de **300**. Ao atingir o limite de ações, o histórico continua disponível para leitura e é possível iniciar outra aventura.

O histórico fica persistido no PostgreSQL. Atualizar a página ou navegar para outra área não apaga a conversa. **Atualizar conversa** apenas consulta o histórico; não solicita outra geração ao modelo local.

As conversas são separadas por conta e personagem. As permissões de acesso ao personagem continuam sendo verificadas pela API. Uma conta de administrador que utiliza um personagem acessível a ela inicia seu próprio histórico, sem ler a conversa privada de outra conta.

A narração não executa operações no jogo. Uma descrição de tesouro ou experiência dentro da história não altera o inventário, o XP, as missões ou as conquistas cadastradas. As regras existentes continuam nos serviços de negócio.

## Correspondência com o modelo do professor

| Elemento do PDF | Implementação no GuildaQuest |
| --- | --- |
| LangChain4j + protocolo compatível com OpenAI no Ollama | `langchain4j` e `langchain4j-open-ai`, ambos na versão 1.4.0, conforme a alternativa manual apresentada |
| Classe de configuração com `OpenAiChatModel` | `config/OpenAiConfig.java` cria um `ChatModel` com endpoint local e valor literal `ollama` no campo de chave do cliente; nenhuma chave real é lida |
| Interface de assistente no pacote `ai` | `ai/MestreRpgAssistant.java` com métodos de abertura e continuação |
| Uso de `ChatModel` | `ai/LangChainMestreRpgAssistant.java` utiliza o modelo para narrar |
| `PromptTemplate` e arquivos `.st` | Três templates em `src/main/resources/prompts/` |
| Controller de integração | `controller/MestreRpgController.java`, documentado no Swagger e protegido por JWT |
| Uso dos dados da aplicação | Nome, classe, nível e experiência do personagem entram no contexto da narração |
| Persistência | Histórico no PostgreSQL do projeto, com JPA e Flyway |

O nome `OpenAiChatModel` pertence ao cliente da biblioteca, que conversa com a API compatível do Ollama em loopback. O servidor não envia as narrações à OpenAI. Foi usada a alternativa de configuração manual que aparece no próprio PDF, mantendo o Spring Boot 4.1.1 do projeto. O exemplo de catálogo foi adaptado para uma mesa de RPG; a aplicação mantém Controller, Service, Repository, Entity e DTO. O banco continua sendo PostgreSQL, em vez do H2 usado na demonstração.

Os templates são lidos pelo **classpath**, portanto também funcionam dentro do JAR. As gerações são solicitadas pelo usuário, sem uma chamada à IA durante o startup. O conteúdo das requisições e respostas do modelo local não é gravado em logs.

## Arquitetura

```text
Tela inicial (mestre.js)
  → MestreRpgController
  → MestreRpgService
      → PersonagemService / AcessoService (permissões e contexto)
      → AventuraRpgStore (reserva e histórico no PostgreSQL)
      → MestreRpgAssistant
          → LangChainMestreRpgAssistant
          → PromptTemplate + ChatModel
          → Ollama local → guildaquest-mestre (qwen2.5:3b)
      → AventuraRpgStore (salva ação e narração após sucesso)
```

Uma geração é reservada em uma transação curta. A chamada de rede acontece **fora da transação do banco**. O resultado é salvo em outra transação. Falhas preservam a última história concluída e liberam a nova tentativa. Reservas interrompidas são recuperáveis após cinco minutos. O cliente aguarda até 120 segundos; a interface aguarda até 135 segundos.

O histórico completo permanece no PostgreSQL. Para caber no modelo local, cada geração recebe até 16.000 caracteres do histórico recente, além das instruções e da ação atual. Acontecimentos antigos podem sair do contexto enviado à IA.

Há no máximo duas gerações simultâneas por instância da aplicação e uma por conversa. O identificador de requisição evita duplicar a última operação concluída em uma repetição; o número de revisão rejeita ações de uma aba com histórico antigo. A interface não envia outra ação enquanto aguarda a resposta.

## Rotas da API

Todas exigem o token JWT do GuildaQuest.

| Método | Rota | Uso |
| --- | --- | --- |
| `GET` | `/ia/mestre/status` | Consultar se a integração está configurada, verificando serviço e modelo instalado, sem gerar texto |
| `GET` | `/ia/mestre/personagens/{id}/aventura` | Recuperar o histórico desta conta/personagem |
| `POST` | `/ia/mestre/personagens/{id}/iniciar` | Criar ou recomeçar a aventura |
| `POST` | `/ia/mestre/personagens/{id}/acoes` | Enviar a ação e obter a próxima cena |

Exemplo para iniciar:

```json
{
  "requisicaoId": "9f3cdba6-55fb-47f7-b419-d422dc92e395",
  "revisao": 0,
  "tema": "Um mistério nas ruínas da floresta"
}
```

Exemplo para continuar após a abertura, usando a revisão retornada pela API:

```json
{
  "requisicaoId": "93c4f6e3-d163-48e1-9e88-a4994d9d4fc7",
  "revisao": 1,
  "acao": "Eu examino as marcas da porta e chamo o guardião."
}
```

Gere um UUID novo para cada operação diferente. Ao repetir a mesma operação após um problema de conexão, reutilize seu identificador. Os exemplos acima são ilustrativos.

## Modelo de dados adicionado na V12

| Tabela | Atributos principais e tipos |
| --- | --- |
| `aventuras_rpg` | `id BIGINT PK`, `user_id BIGINT FK`, `personagem_id BIGINT FK`, `tema VARCHAR(300)`, `revisao BIGINT`, `turnos INTEGER`, `gerando BOOLEAN`, `operacao_id VARCHAR(36)`, `ultima_requisicao_id VARCHAR(36)`, `geracao_iniciada_em TIMESTAMPTZ`, `criada_em TIMESTAMPTZ`, `atualizada_em TIMESTAMPTZ`, `versao BIGINT` |
| `mensagens_rpg` | `id BIGINT PK`, `aventura_id BIGINT FK`, `ordem INTEGER`, `autor VARCHAR(10)`, `texto VARCHAR(6000)`, `criada_em TIMESTAMPTZ` |

Em `aventuras_rpg`, os campos `operacao_id`, `ultima_requisicao_id` e `geracao_iniciada_em` podem ser nulos. Os demais são obrigatórios. Todos os campos de `mensagens_rpg` são obrigatórios. Há unicidade de `(user_id, personagem_id)` e de `(aventura_id, ordem)`. As FKs usam `ON DELETE CASCADE` para as dependências da conversa.

```mermaid
erDiagram
    users ||--o{ aventuras_rpg : possui
    personagens ||--o{ aventuras_rpg : participa
    aventuras_rpg ||--o{ mensagens_rpg : registra
```

O autor é `MESTRE` ou `JOGADOR`. Uma aventura recém-iniciada tem uma mensagem de abertura; cada ação bem-sucedida acrescenta a mensagem do jogador e a próxima narração.

## Erros e diagnóstico

| Situação | Comportamento |
| --- | --- |
| IA desativada ou endereço inválido | A interface informa indisponibilidade; a API de geração retorna `503` |
| Ollama desligado | Mensagem para iniciar o serviço local; a aplicação e o login continuam disponíveis |
| Modelo não instalado | Mensagem para executar `scripts/preparar-mestre-local.ps1`; histórico preservado |
| Resposta inválida ou falha de conexão com o provedor | `502`; texto digitado e histórico preservados |
| Demora identificada como timeout | `504`; nova tentativa disponível |
| Duas gerações já em execução | `429`; aguarde antes de enviar novamente |
| Conversa ocupada ou revisão antiga | `409`; aguarde ou atualize o histórico |
| Personagem de outro jogador | `403`, conforme as permissões da aplicação |

## Verificação

Os testes automatizados usam um banco PostgreSQL separado e respostas simuladas da IA. Há um teste com o **cliente real do LangChain4j contra um servidor HTTP local**, verificando os papéis `system`, `assistant` e `user`, o contexto do personagem e a leitura dos templates. Não há consumo da API paga nos testes.

A suíte cobre persistência, permissões, repetição de requisição, concorrência, preservação em falhas, reinício da aventura, limite de turnos e exclusões em cascata. A interface é testada no navegador com uma API simulada, incluindo celular e renderização segura do texto.

Em 03/12/2026, passaram 44 testes do backend e 15 cenários de interface. O teste real utilizou a API completa com JWT e PostgreSQL isolado: abertura em 99 segundos, continuação em 8 segundos, histórico preservado e renderizado no navegador. A primeira resposta pode levar de um a dois minutos neste notebook.

O modelo é executado no computador que hospeda o backend. Em outro computador, instale o Ollama e prepare o modelo novamente. Os pesos não acompanham o repositório.

Referências: [LangChain4j](https://docs.langchain4j.dev/tutorials/spring-boot-integration/), [Ollama no Windows](https://docs.ollama.com/windows), [compatibilidade de API](https://docs.ollama.com/api/openai-compatibility), [Qwen2.5:3b](https://ollama.com/library/qwen2.5:3b).

A partida automática foi verificada com Ollama desligado: o backend iniciou o serviço, preparou o modelo usando os pesos existentes e o endpoint autenticado `/ia/mestre/status` confirmou disponibilidade. Nos testes automatizados, `guildaquest.ia.auto-start=false` evita abrir o modelo instalado na máquina.
