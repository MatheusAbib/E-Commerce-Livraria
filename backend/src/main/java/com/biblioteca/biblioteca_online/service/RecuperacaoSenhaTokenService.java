package com.biblioteca.biblioteca_online.service;

import com.biblioteca.biblioteca_online.model.Cliente;
import com.biblioteca.biblioteca_online.model.RecuperacaoSenha;
import com.biblioteca.biblioteca_online.repository.ClienteRepository;
import com.biblioteca.biblioteca_online.repository.RecuperacaoSenhaRepository;

import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;
import jakarta.persistence.PersistenceContext;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.Base64;
import java.util.HexFormat;
import java.util.Optional;

@Service
public class RecuperacaoSenhaTokenService {

    private final RecuperacaoSenhaRepository repository;
    private final ClienteRepository clienteRepository;
    private final SecureRandom secureRandom = new SecureRandom();

    @PersistenceContext
    private EntityManager entityManager;

    @Value("${recuperacao.senha.expiracao-minutos:30}")
    private long expiracaoMinutos;

    @Value("${recuperacao.senha.intervalo-segundos:60}")
    private long intervaloSegundos;

    public RecuperacaoSenhaTokenService(
            RecuperacaoSenhaRepository repository,
            ClienteRepository clienteRepository) {

        this.repository = repository;
        this.clienteRepository = clienteRepository;
    }

    public record TokenGerado(
            String token,
            Long clienteId,
            String nome,
            String email,
            boolean possuiSenha
    ) {}

    @Transactional
    public Optional<TokenGerado> gerarToken(
            Long clienteId,
            String emailSolicitado) {

        Optional<Cliente> conta =
                clienteRepository.buscarPorIdComBloqueio(clienteId);

        if (conta.isEmpty()) {
            return Optional.empty();
        }

        Cliente cliente = conta.get();

        entityManager.refresh(
                cliente,
                LockModeType.PESSIMISTIC_WRITE
        );

        if (!cliente.isAtivo()
                || cliente.getEmail() == null
                || cliente.getEmail().isBlank()
                || emailSolicitado == null
                || !cliente.getEmail().equalsIgnoreCase(emailSolicitado)) {
            return Optional.empty();
        }

        LocalDateTime agora =
                LocalDateTime.now(ZoneOffset.UTC);

        Optional<RecuperacaoSenha> ultimoToken =
                repository.findFirstByClienteIdOrderByCriadoEmDescIdDesc(
                        clienteId
                );

        if (ultimoToken.isPresent()
                && ultimoToken.get().getCriadoEm()
                        .plusSeconds(intervaloSegundos)
                        .isAfter(agora)) {
            return Optional.empty();
        }

        repository.invalidarTokensAnteriores(
                clienteId,
                agora
        );

        byte[] bytes = new byte[32];

        secureRandom.nextBytes(bytes);

        String token = Base64.getUrlEncoder()
                .withoutPadding()
                .encodeToString(bytes);

        RecuperacaoSenha registro = new RecuperacaoSenha();

        registro.setClienteId(clienteId);
        registro.setTokenHash(gerarHash(token));
        registro.setCriadoEm(agora);
        registro.setExpiraEm(
                agora.plusMinutes(expiracaoMinutos)
        );

        repository.saveAndFlush(registro);

        return Optional.of(
                new TokenGerado(
                        token,
                        clienteId,
                        cliente.getNome(),
                        cliente.getEmail(),
                        cliente.isPossuiSenha()
                )
        );
    }

    @Transactional(readOnly = true)
    public Optional<Long> identificarCliente(String token) {

        if (!formatoValido(token)) {
            return Optional.empty();
        }

        return repository.buscarTokenValido(
                gerarHash(token),
                LocalDateTime.now(ZoneOffset.UTC)
        ).map(RecuperacaoSenha::getClienteId);
    }

    @Transactional(
            propagation = org.springframework.transaction.annotation.Propagation.MANDATORY
    )
    public boolean consumirToken(
            String token,
            Long clienteId) {

        if (!formatoValido(token) || clienteId == null) {
            return false;
        }

        return repository.consumirToken(
                gerarHash(token),
                clienteId,
                LocalDateTime.now(ZoneOffset.UTC)
        ) == 1;
    }

    @Transactional(
            propagation = org.springframework.transaction.annotation.Propagation.MANDATORY
    )
    public void invalidarTokensDoCliente(Long clienteId) {

        repository.invalidarTokensAnteriores(
                clienteId,
                LocalDateTime.now(ZoneOffset.UTC)
        );
    }

    public boolean formatoValido(String token) {

        return token != null
                && token.matches("[A-Za-z0-9_-]{43}");
    }

    private String gerarHash(String token) {

        try {
            MessageDigest digest =
                    MessageDigest.getInstance("SHA-256");

            byte[] hash = digest.digest(
                    token.getBytes(StandardCharsets.UTF_8)
            );

            return HexFormat.of().formatHex(hash);

        } catch (NoSuchAlgorithmException exception) {

            throw new IllegalStateException(
                    "Algoritmo SHA-256 indisponível.",
                    exception
            );
        }
    }
}