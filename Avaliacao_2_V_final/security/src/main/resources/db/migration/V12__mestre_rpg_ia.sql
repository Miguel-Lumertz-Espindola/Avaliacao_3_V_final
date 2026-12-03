CREATE TABLE aventuras_rpg (
 id BIGSERIAL PRIMARY KEY,
 user_id BIGINT NOT NULL REFERENCES users(id) ON DELETE CASCADE,
 personagem_id BIGINT NOT NULL REFERENCES personagens(id) ON DELETE CASCADE,
 tema VARCHAR(300) NOT NULL,
 revisao BIGINT NOT NULL DEFAULT 0 CHECK (revisao >= 0),
 turnos INTEGER NOT NULL DEFAULT 0 CHECK (turnos BETWEEN 0 AND 20),
 gerando BOOLEAN NOT NULL DEFAULT FALSE,
 operacao_id VARCHAR(36),
 ultima_requisicao_id VARCHAR(36),
 geracao_iniciada_em TIMESTAMP WITH TIME ZONE,
 criada_em TIMESTAMP WITH TIME ZONE NOT NULL,
 atualizada_em TIMESTAMP WITH TIME ZONE NOT NULL,
 versao BIGINT NOT NULL DEFAULT 0,
 CONSTRAINT uq_aventura_conta_personagem UNIQUE(user_id,personagem_id),
 CONSTRAINT ck_aventura_geracao CHECK (NOT gerando OR (operacao_id IS NOT NULL AND geracao_iniciada_em IS NOT NULL))
);
CREATE INDEX ix_aventuras_rpg_personagem ON aventuras_rpg(personagem_id);
CREATE TABLE mensagens_rpg (
 id BIGSERIAL PRIMARY KEY,
 aventura_id BIGINT NOT NULL REFERENCES aventuras_rpg(id) ON DELETE CASCADE,
 ordem INTEGER NOT NULL CHECK (ordem > 0),
 autor VARCHAR(10) NOT NULL CHECK (autor IN ('MESTRE','JOGADOR')),
 texto VARCHAR(6000) NOT NULL CHECK (length(btrim(texto)) > 0),
 criada_em TIMESTAMP WITH TIME ZONE NOT NULL,
 CONSTRAINT uq_mensagem_aventura_ordem UNIQUE(aventura_id,ordem)
);
