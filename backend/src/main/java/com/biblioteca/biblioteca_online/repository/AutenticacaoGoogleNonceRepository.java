package com.biblioteca.biblioteca_online.repository;

import com.biblioteca.biblioteca_online.model.AutenticacaoGoogleNonce;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;

@Repository
public interface AutenticacaoGoogleNonceRepository
        extends JpaRepository<AutenticacaoGoogleNonce, Long> {

    @Modifying
    @Query("""
        UPDATE AutenticacaoGoogleNonce n
        SET n.utilizadoEm = :agora
        WHERE n.nonceHash = :hash
        AND n.utilizadoEm IS NULL
        AND n.expiraEm > :agora
        """)
    int consumirNonce(
        @Param("hash") String hash,
        @Param("agora") LocalDateTime agora
    );

    @Modifying
    @Query("""
        DELETE FROM AutenticacaoGoogleNonce n
        WHERE n.expiraEm <= :agora
        """)
    int excluirExpirados(@Param("agora") LocalDateTime agora);
}