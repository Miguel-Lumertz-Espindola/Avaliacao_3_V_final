package com.example.security.entity;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;
import java.time.Instant;
@Entity @Table(name="aventuras_rpg") @Getter @Setter
public class AventuraRpg {
    @Id @GeneratedValue(strategy=GenerationType.IDENTITY) private Long id;
    @ManyToOne(fetch=FetchType.LAZY, optional=false) @JoinColumn(name="user_id", nullable=false) private User usuario;
    @ManyToOne(fetch=FetchType.LAZY, optional=false) @JoinColumn(name="personagem_id", nullable=false) private Personagem personagem;
    @Column(nullable=false,length=300) private String tema = "Fantasia medieval e exploração";
    @Column(nullable=false) private long revisao;
    @Column(nullable=false) private int turnos;
    @Column(nullable=false) private boolean gerando;
    @Column(name="operacao_id",length=36) private String operacaoId;
    @Column(name="ultima_requisicao_id",length=36) private String ultimaRequisicaoId;
    @Column(name="geracao_iniciada_em") private Instant geracaoIniciadaEm;
    @Column(name="criada_em",nullable=false) private Instant criadaEm = Instant.now();
    @Column(name="atualizada_em",nullable=false) private Instant atualizadaEm = Instant.now();
    @Version @Column(nullable=false) private long versao;
}
