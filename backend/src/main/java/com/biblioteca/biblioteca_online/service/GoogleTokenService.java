package com.biblioteca.biblioteca_online.service;

import com.biblioteca.biblioteca_online.dto.GoogleUsuarioDTO;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.oauth2.core.OAuth2Error;
import org.springframework.security.oauth2.core.OAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2TokenValidatorResult;
import org.springframework.security.oauth2.core.DelegatingOAuth2TokenValidator;
import org.springframework.security.oauth2.jose.jws.SignatureAlgorithm;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtException;
import org.springframework.security.oauth2.jwt.JwtTimestampValidator;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Locale;

@Service
public class GoogleTokenService {

    private static final String GOOGLE_JWKS_URI =
            "https://www.googleapis.com/oauth2/v3/certs";

    private static final List<String> EMISSORES_VALIDOS = List.of(
            "https://accounts.google.com",
            "accounts.google.com"
    );

    private final NimbusJwtDecoder decoder;
    private final GoogleNonceService nonceService;
    private final String clientId;

    public GoogleTokenService(
            @Value("${google.oauth.client-id}") String clientId,
            GoogleNonceService nonceService) {

        this.clientId = clientId;
        this.nonceService = nonceService;

        this.decoder = NimbusJwtDecoder
                .withJwkSetUri(GOOGLE_JWKS_URI)
                .jwsAlgorithm(SignatureAlgorithm.RS256)
                .build();

        OAuth2TokenValidator<Jwt> validador =
                new DelegatingOAuth2TokenValidator<>(
                        new JwtTimestampValidator(Duration.ofSeconds(30)),
                        this::validarClaims
                );

        this.decoder.setJwtValidator(validador);
    }

    private OAuth2TokenValidatorResult validarClaims(Jwt jwt) {

        String emissor = jwt.getClaimAsString("iss");

        if (emissor == null ||
                !EMISSORES_VALIDOS.contains(emissor)) {
            return falha("Emissor invalido");
        }

        if (jwt.getAudience() == null ||
                !jwt.getAudience().contains(clientId)) {
            return falha("Audiencia invalida");
        }

        String azp = jwt.getClaimAsString("azp");

        if ((azp != null && !clientId.equals(azp)) ||
                (jwt.getAudience().size() > 1 &&
                        !clientId.equals(azp))) {
            return falha("Cliente autorizado invalido");
        }

        Instant agora = Instant.now();

        if (jwt.getExpiresAt() == null ||
                !jwt.getExpiresAt().isAfter(agora)) {
            return falha("Token expirado");
        }

        if (jwt.getIssuedAt() == null ||
                jwt.getIssuedAt().isAfter(agora.plusSeconds(30))) {
            return falha("Data de emissao invalida");
        }

        String sub = jwt.getSubject();

        if (sub == null ||
                sub.isBlank() ||
                sub.length() > 255) {
            return falha("Identificador Google invalido");
        }

        String email = jwt.getClaimAsString("email");

        if (email == null ||
                email.isBlank() ||
                email.length() > 255 ||
                !email.contains("@")) {
            return falha("E-mail invalido");
        }

        if (!Boolean.TRUE.equals(
                jwt.getClaimAsBoolean("email_verified"))) {
            return falha("E-mail nao verificado");
        }

        String nonce = jwt.getClaimAsString("nonce");

        if (nonce == null ||
                !nonce.matches("[A-Za-z0-9_-]{43}")) {
            return falha("Nonce invalido");
        }

        return OAuth2TokenValidatorResult.success();
    }

    private OAuth2TokenValidatorResult falha(String mensagem) {
        return OAuth2TokenValidatorResult.failure(
                new OAuth2Error(
                        "invalid_token",
                        mensagem,
                        null
                )
        );
    }

    public GoogleUsuarioDTO validarToken(String credential) {

        if (credential == null ||
                credential.isBlank() ||
                credential.length() > 16384) {
            throw new IllegalArgumentException(
                    "Credencial Google invalida."
            );
        }

        Jwt jwt;

        try {
            jwt = decoder.decode(credential);
        } catch (JwtException | IllegalArgumentException e) {
            throw new IllegalArgumentException(
                    "Nao foi possivel validar a autenticacao Google."
            );
        }

        String nonce = jwt.getClaimAsString("nonce");

        if (!nonceService.consumirNonce(nonce)) {
            throw new IllegalArgumentException(
                    "Autenticacao expirada ou ja utilizada. Tente novamente."
            );
        }

        String email = jwt.getClaimAsString("email")
                .trim()
                .toLowerCase(Locale.ROOT);

        String nome = jwt.getClaimAsString("name");

        if (nome == null || nome.isBlank()) {
            nome = email.substring(0, email.indexOf("@"));
        }

        nome = nome.trim();

        if (nome.length() > 255) {
            nome = nome.substring(0, 255);
        }

        return new GoogleUsuarioDTO(
                jwt.getSubject(),
                nome,
                email
        );
    }
}