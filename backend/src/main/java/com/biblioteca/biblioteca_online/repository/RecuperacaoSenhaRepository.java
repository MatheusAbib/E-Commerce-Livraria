package com.biblioteca.biblioteca_online.repository;

import com.biblioteca.biblioteca_online.model.RecuperacaoSenha;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.Optional;

@Repository
public interface RecuperacaoSenhaRepository
        extends JpaRepository<RecuperacaoSenha, Long> {

    Optional<RecuperacaoSenha> findByTokenHash(
            String tokenHash
    );

    Optional<RecuperacaoSenha>
            findFirstByClienteIdOrderByCriadoEmDescIdDesc(
                    Long clienteId
            );

    @Query("""
        SELECT r FROM RecuperacaoSenha r
        WHERE r.tokenHash = :hash
        AND r.utilizadoEm IS NULL
        AND r.expiraEm > :agora
        """)
    Optional<RecuperacaoSenha> buscarTokenValido(
            @Param("hash") String hash,
            @Param("agora") LocalDateTime agora
    );

    @Modifying
    @Query("""
        UPDATE RecuperacaoSenha r
        SET r.utilizadoEm = :agora
        WHERE r.clienteId = :clienteId
        AND r.utilizadoEm IS NULL
        """)
    int invalidarTokensAnteriores(
            @Param("clienteId") Long clienteId,
            @Param("agora") LocalDateTime agora
    );

    @Modifying
    @Query("""
        UPDATE RecuperacaoSenha r
        SET r.utilizadoEm = :agora
        WHERE r.tokenHash = :hash
        AND r.clienteId = :clienteId
        AND r.utilizadoEm IS NULL
        AND r.expiraEm > :agora
        """)
    int consumirToken(
            @Param("hash") String hash,
            @Param("clienteId") Long clienteId,
            @Param("agora") LocalDateTime agora
    );

    @Modifying
    @Query("""
        DELETE FROM RecuperacaoSenha r
        WHERE r.expiraEm <= :limite
        """)
    int excluirExpirados(
            @Param("limite") LocalDateTime limite
    );
}