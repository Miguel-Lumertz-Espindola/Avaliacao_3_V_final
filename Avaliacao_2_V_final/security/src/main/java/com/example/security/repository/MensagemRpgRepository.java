package com.example.security.repository;
import com.example.security.entity.MensagemRpg;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;
import java.util.List;
public interface MensagemRpgRepository extends JpaRepository<MensagemRpg,Long> {
    List<MensagemRpg> findByAventuraIdOrderByOrdemAsc(Long aventuraId);
    @Modifying @Query("delete from MensagemRpg m where m.aventura.id=:id")
    void apagarHistorico(@Param("id") Long aventuraId);
}
