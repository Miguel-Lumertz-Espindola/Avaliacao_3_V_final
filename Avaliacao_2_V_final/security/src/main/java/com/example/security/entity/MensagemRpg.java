package com.example.security.entity;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;
import java.time.Instant;
@Entity @Table(name="mensagens_rpg") @Getter @Setter
public class MensagemRpg {
    @Id @GeneratedValue(strategy=GenerationType.IDENTITY) private Long id;
    @ManyToOne(fetch=FetchType.LAZY, optional=false) @JoinColumn(name="aventura_id",nullable=false) private AventuraRpg aventura;
    @Column(nullable=false) private int ordem;
    @Column(nullable=false,length=10) private String autor;
    @Column(nullable=false,length=6000) private String texto;
    @Column(name="criada_em",nullable=false) private Instant criadaEm = Instant.now().truncatedTo(java.time.temporal.ChronoUnit.MICROS);
}
