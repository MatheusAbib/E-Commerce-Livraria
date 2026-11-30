package com.biblioteca.biblioteca_online.service;

import com.biblioteca.biblioteca_online.model.Cliente;
import com.biblioteca.biblioteca_online.repository.ClienteRepository;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import org.springframework.stereotype.Service;

import java.util.Optional;

@Service
public class RecuperacaoSenhaService {

    private static final Logger logger =
            LoggerFactory.getLogger(RecuperacaoSenhaService.class);

    public static final String MENSAGEM_SOLICITACAO =
            "Se o e-mail informado estiver associado a uma conta ativa, "
            + "você receberá as instruções para definir sua senha.";

    private final ClienteRepository clienteRepository;

    private final RecuperacaoSenhaTokenService tokenService;

    private final RecuperacaoSenhaEmailService emailService;

    private final ClienteService clienteService;

    public RecuperacaoSenhaService(
            ClienteRepository clienteRepository,
            RecuperacaoSenhaTokenService tokenService,
            RecuperacaoSenhaEmailService emailService,
            ClienteService clienteService) {

        this.clienteRepository = clienteRepository;
        this.tokenService = tokenService;
        this.emailService = emailService;
        this.clienteService = clienteService;
    }

    public boolean validarToken(String token) {

        return tokenService.identificarCliente(token)
                .flatMap(clienteRepository::findById)
                .filter(Cliente::isAtivo)
                .isPresent();
    }

    public void redefinirSenha(
            String token,
            String senha,
            String confirmacaoSenha) {

        clienteService.redefinirSenhaPorToken(
                token,
                senha,
                confirmacaoSenha,
                tokenService
        );
    }

    public String solicitarRecuperacao(String email) {

        if (email == null || email.isBlank()) {
            return MENSAGEM_SOLICITACAO;
        }

        String emailNormalizado = email.trim();

        if (emailNormalizado.length() > 255
                || !emailNormalizado.matches(
                        "^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$")) {

            return MENSAGEM_SOLICITACAO;
        }

        try {

            Optional<Cliente> conta =
                    clienteRepository.findByEmailIgnoreCase(
                            emailNormalizado
                    );

            if (conta.isEmpty()) {
                return MENSAGEM_SOLICITACAO;
            }

            Cliente cliente = conta.get();

            if (!cliente.isAtivo()) {
                return MENSAGEM_SOLICITACAO;
            }

            Optional<RecuperacaoSenhaTokenService.TokenGerado>
                    tokenGerado = tokenService.gerarToken(
                            cliente.getId(),
                            emailNormalizado
                    );

            if (tokenGerado.isEmpty()) {
                return MENSAGEM_SOLICITACAO;
            }

            RecuperacaoSenhaTokenService.TokenGerado dados =
                    tokenGerado.get();

            emailService.enviarEmail(
                    dados.nome(),
                    dados.email(),
                    dados.token(),
                    dados.possuiSenha()
            );

            logger.info(
                    "Solicitação de recuperação de senha processada."
            );

        } catch (RuntimeException exception) {

            logger.error(
                    "Não foi possível processar a solicitação de recuperação. Tipo: {}",
                    exception.getClass().getSimpleName()
            );
        }

        return MENSAGEM_SOLICITACAO;
    }
}