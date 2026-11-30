package com.biblioteca.biblioteca_online.controller;

import com.biblioteca.biblioteca_online.dto.SolicitacaoRecuperacaoSenhaDTO;
import com.biblioteca.biblioteca_online.dto.ValidacaoRecuperacaoSenhaDTO;
import com.biblioteca.biblioteca_online.dto.RedefinicaoSenhaDTO;
import com.biblioteca.biblioteca_online.service.RecuperacaoSenhaService;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;
import java.util.concurrent.Executor;
import java.util.concurrent.RejectedExecutionException;
import org.springframework.beans.factory.annotation.Qualifier;

@RestController
@RequestMapping("/api/clientes/recuperacao-senha")
public class RecuperacaoSenhaController {

    private static final Logger logger =
            LoggerFactory.getLogger(
                    RecuperacaoSenhaController.class
            );

    private final RecuperacaoSenhaService recuperacaoSenhaService;

    private final Executor recuperacaoSenhaExecutor;

    public RecuperacaoSenhaController(
            RecuperacaoSenhaService recuperacaoSenhaService,
            @Qualifier("recuperacaoSenhaExecutor")
            Executor recuperacaoSenhaExecutor) {

        this.recuperacaoSenhaService = recuperacaoSenhaService;
        this.recuperacaoSenhaExecutor = recuperacaoSenhaExecutor;
    }

    @PostMapping("/solicitar")
    public ResponseEntity<Map<String, Object>> solicitar(
            @RequestBody SolicitacaoRecuperacaoSenhaDTO request) {

        String email = request == null
                ? null
                : request.email();

        if (email != null && email.length() <= 255) {

            try {

                recuperacaoSenhaExecutor.execute(() ->
                        recuperacaoSenhaService
                                .solicitarRecuperacao(email)
                );

            } catch (RejectedExecutionException exception) {

                logger.warn(
                        "Fila de recuperação de senha temporariamente indisponível."
                );

                return ResponseEntity
                        .status(HttpStatus.SERVICE_UNAVAILABLE)
                        .cacheControl(CacheControl.noStore())
                        .header("Retry-After", "60")
                        .body(Map.of(
                                "message",
                                "Serviço temporariamente ocupado. Tente novamente em instantes."
                        ));
            }
        }

        return ResponseEntity.ok()
                .cacheControl(CacheControl.noStore())
                .body(Map.of(
                        "message",
                        RecuperacaoSenhaService.MENSAGEM_SOLICITACAO
                ));
    }

    @PostMapping("/validar")
    public ResponseEntity<Map<String, Object>> validar(
            @RequestBody ValidacaoRecuperacaoSenhaDTO request) {

        try {

            boolean valido =
                    recuperacaoSenhaService.validarToken(
                            request.token()
                    );

            if (!valido) {

                return ResponseEntity.badRequest()
                        .cacheControl(CacheControl.noStore())
                        .body(Map.of(
                                "valido", false,
                                "message",
                                "O link é inválido ou está expirado."
                        ));
            }

            return ResponseEntity.ok()
                    .cacheControl(CacheControl.noStore())
                    .body(Map.of(
                            "valido", true,
                            "message", "Link válido."
                    ));

        } catch (RuntimeException exception) {

            logger.error(
                    "Falha na validação do token. Tipo: {}",
                    exception.getClass().getSimpleName()
            );

            return ResponseEntity
                    .status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .cacheControl(CacheControl.noStore())
                    .body(Map.of(
                            "message",
                            "Não foi possível validar o link."
                    ));
        }
    }

    @PostMapping("/redefinir")
    public ResponseEntity<Map<String, Object>> redefinir(
            @RequestBody RedefinicaoSenhaDTO request) {

        try {

            recuperacaoSenhaService.redefinirSenha(
                    request.token(),
                    request.senha(),
                    request.confirmacaoSenha()
            );

            return ResponseEntity.ok()
                    .cacheControl(CacheControl.noStore())
                    .body(Map.of(
                            "message",
                            "Senha definida com sucesso. Entre novamente na sua conta."
                    ));

        } catch (IllegalArgumentException exception) {

            return ResponseEntity.badRequest()
                    .cacheControl(CacheControl.noStore())
                    .body(Map.of(
                            "message",
                            exception.getMessage() == null
                                    ? "Não foi possível definir a senha."
                                    : exception.getMessage()
                    ));

        } catch (RuntimeException exception) {

            logger.error(
                    "Falha na redefinição de senha. Tipo: {}",
                    exception.getClass().getSimpleName()
            );

            return ResponseEntity
                    .status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .cacheControl(CacheControl.noStore())
                    .body(Map.of(
                            "message",
                            "Não foi possível definir a senha. Tente novamente."
                    ));
        }
    }
}