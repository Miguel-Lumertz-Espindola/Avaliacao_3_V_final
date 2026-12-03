package com.example.security.repository;
import com.example.security.entity.AventuraRpg;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;
import jakarta.persistence.LockModeType;
import java.util.Optional;
public interface AventuraRpgRepository extends JpaRepository<AventuraRpg,Long> {
    Optional<AventuraRpg> findByUsuarioIdAndPersonagemId(Long userId,Long personagemId);
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select a from AventuraRpg a where a.usuario.id=:userId and a.personagem.id=:personagemId")
    Optional<AventuraRpg> bloquear(@Param("userId") Long userId,@Param("personagemId") Long personagemId);
}
