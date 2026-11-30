package com.biblioteca.biblioteca_online.service;

import com.biblioteca.biblioteca_online.model.AutenticacaoGoogleNonce;
import com.biblioteca.biblioteca_online.repository.AutenticacaoGoogleNonceRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.Base64;
import java.util.HexFormat;

@Service
public class GoogleNonceService {

    private final AutenticacaoGoogleNonceRepository repository;
    private final SecureRandom secureRandom = new SecureRandom();

    @Value("${google.oauth.nonce-expiration-minutes:5}")
    private long expirationMinutes;

    public GoogleNonceService(
            AutenticacaoGoogleNonceRepository repository) {
        this.repository = repository;
    }

    @Transactional
    public String gerarNonce() {
        byte[] bytes = new byte[32];
        secureRandom.nextBytes(bytes);

        String nonce = Base64.getUrlEncoder()
                .withoutPadding()
                .encodeToString(bytes);

        LocalDateTime agora = LocalDateTime.now(ZoneOffset.UTC);

        AutenticacaoGoogleNonce registro =
                new AutenticacaoGoogleNonce();

        registro.setNonceHash(gerarHash(nonce));
        registro.setCriadoEm(agora);
        registro.setExpiraEm(
                agora.plusMinutes(expirationMinutes)
        );

        repository.save(registro);

        return nonce;
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public boolean consumirNonce(String nonce) {
        if (nonce == null ||
                !nonce.matches("[A-Za-z0-9_-]{43}")) {
            return false;
        }

        return repository.consumirNonce(
                gerarHash(nonce),
                LocalDateTime.now(ZoneOffset.UTC)
        ) == 1;
    }

    @Transactional
    public int limparNoncesExpirados() {
        return repository.excluirExpirados(
                LocalDateTime.now(ZoneOffset.UTC)
        );
    }

    private String gerarHash(String valor) {
        try {
            MessageDigest digest =
                    MessageDigest.getInstance("SHA-256");

            byte[] hash = digest.digest(
                    valor.getBytes(StandardCharsets.UTF_8)
            );

            return HexFormat.of().formatHex(hash);

        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(
                    "Algoritmo SHA-256 indisponivel", e
            );
        }
    }
}