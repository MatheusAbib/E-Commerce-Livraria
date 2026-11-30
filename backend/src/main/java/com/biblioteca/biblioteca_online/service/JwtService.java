package com.biblioteca.biblioteca_online.service;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.SignatureAlgorithm;
import io.jsonwebtoken.security.Keys;

import org.springframework.stereotype.Service;
import org.springframework.beans.factory.annotation.Value;

import java.security.Key;
import java.util.Base64;
import java.util.Date;
import java.util.HashMap;
import java.util.Map;
import java.util.function.Function;

@Service
public class JwtService {

    @Value("${jwt.secret}")
    private String secretKey;

    private static final long EXPIRATION_TIME = 86400000;
    private static final String SUBJECT_PREFIX = "cliente:";

    private Key getSigningKey() {
        byte[] keyBytes = Base64.getDecoder().decode(secretKey);

        if (keyBytes.length < 32) {
            throw new IllegalStateException(
                    "A chave JWT deve possuir pelo menos 256 bits."
            );
        }

        return Keys.hmacShaKeyFor(keyBytes);
    }

    public String extractUsername(String token) {
        return extractClaim(token, Claims::getSubject);
    }

    public Date extractExpiration(String token) {
        return extractClaim(token, Claims::getExpiration);
    }

    public <T> T extractClaim(
            String token,
            Function<Claims, T> claimsResolver) {

        return claimsResolver.apply(extractAllClaims(token));
    }

    private Claims extractAllClaims(String token) {
        return Jwts.parserBuilder()
                .setSigningKey(getSigningKey())
                .build()
                .parseClaimsJws(token)
                .getBody();
    }

    public Long extractClienteId(String token) {
        Claims claims = extractAllClaims(token);

        String subject = claims.getSubject();

        if (subject == null ||
                !subject.startsWith(SUBJECT_PREFIX)) {
            throw new JwtException(
                    "Formato de token desatualizado."
            );
        }

        Long clienteId;

        try {
            clienteId = Long.valueOf(
                    subject.substring(SUBJECT_PREFIX.length())
            );
        } catch (NumberFormatException e) {
            throw new JwtException(
                    "Identidade do cliente inválida."
            );
        }

        Long userId = claims.get("userId", Long.class);

        if (clienteId <= 0 ||
                !clienteId.equals(userId) ||
                claims.getExpiration() == null ||
                !claims.getExpiration().after(new Date())) {
            throw new JwtException(
                    "Token de autenticação inválido."
            );
        }

        return clienteId;
    }

    public long extractVersaoAutenticacao(String token) {

        Long versao = extractAllClaims(token)
                .get("versaoAutenticacao", Long.class);

        if (versao == null || versao < 0) {
            throw new JwtException(
                    "Versão de autenticação inválida ou desatualizada."
            );
        }

        return versao;
    }

    public String generateToken(
            Long clienteId,
            long versaoAutenticacao,
            Map<String, Object> extraClaims) {

        if (versaoAutenticacao < 0) {
            throw new IllegalArgumentException(
                    "Versão de autenticação inválida."
            );
        }

        if (clienteId == null || clienteId <= 0) {
            throw new IllegalArgumentException(
                    "Identidade do cliente inválida."
            );
        }

        Map<String, Object> claims =
                new HashMap<>(extraClaims);

        claims.put("userId", clienteId);
        claims.put("versaoAutenticacao", versaoAutenticacao);

        long agora = System.currentTimeMillis();

        return Jwts.builder()
                .setClaims(claims)
                .setSubject(SUBJECT_PREFIX + clienteId)
                .setIssuedAt(new Date(agora))
                .setExpiration(
                        new Date(agora + EXPIRATION_TIME)
                )
                .signWith(
                        getSigningKey(),
                        SignatureAlgorithm.HS256
                )
                .compact();
    }

    public String generateToken(
            Long clienteId,
            long versaoAutenticacao) {

        return generateToken(
                clienteId,
                versaoAutenticacao,
                Map.of()
        );
    }

    public Boolean validateToken(String token) {
        try {
            extractClienteId(token);
            extractVersaoAutenticacao(token);
            return true;
        } catch (JwtException | IllegalArgumentException e) {
            return false;
        }
    }

    public Boolean validateToken(
            String token,
            Long clienteId) {

        try {
            extractVersaoAutenticacao(token);
            return extractClienteId(token).equals(clienteId);
        } catch (JwtException | IllegalArgumentException e) {
            return false;
        }
    }

    public Long extractUserId(String token) {
        return extractClienteId(token);
    }

    public String extractPerfil(String token) {
        return extractClaim(
                token,
                claims -> claims.get("perfil", String.class)
        );
    }
}