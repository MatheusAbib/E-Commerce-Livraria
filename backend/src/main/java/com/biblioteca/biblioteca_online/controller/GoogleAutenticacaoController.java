package com.biblioteca.biblioteca_online.controller;

import com.biblioteca.biblioteca_online.dto.GoogleLoginRequest;
import com.biblioteca.biblioteca_online.dto.GoogleDesvinculacaoRequest;
import com.biblioteca.biblioteca_online.dto.GoogleAutenticacaoResultadoDTO;
import com.biblioteca.biblioteca_online.model.Cliente;
import com.biblioteca.biblioteca_online.model.Log;
import com.biblioteca.biblioteca_online.service.GoogleAutenticacaoService;
import com.biblioteca.biblioteca_online.service.GoogleNonceService;
import com.biblioteca.biblioteca_online.service.JwtService;
import com.biblioteca.biblioteca_online.service.LogService;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.HashMap;
import java.util.Map;

@RestController
@RequestMapping("/api/clientes/google")
public class GoogleAutenticacaoController {

    private final GoogleNonceService nonceService;
    private final GoogleAutenticacaoService autenticacaoService;
    private final JwtService jwtService;
    private final LogService logService;

    public GoogleAutenticacaoController(
            GoogleNonceService nonceService,
            GoogleAutenticacaoService autenticacaoService,
            JwtService jwtService,
            LogService logService) {

        this.nonceService = nonceService;
        this.autenticacaoService = autenticacaoService;
        this.jwtService = jwtService;
        this.logService = logService;
    }

    @PostMapping("/nonce")
    public ResponseEntity<?> gerarNonce() {

        String nonce = nonceService.gerarNonce();

        return ResponseEntity.ok()
                .cacheControl(CacheControl.noStore())
                .body(Map.of("nonce", nonce));
    }

    @org.springframework.security.access.prepost.PreAuthorize("isAuthenticated()")
    @PostMapping("/vincular")
    public ResponseEntity<?> vincular(
            @RequestBody GoogleLoginRequest request,
            org.springframework.security.core.Authentication authentication) {

        try {

            autenticacaoService.vincularPeloPerfil(
                    authentication.getName(),
                    request.credential(),
                    request.senha()
            );

            return ResponseEntity.ok()
                    .cacheControl(CacheControl.noStore())
                    .body(Map.of(
                            "status", "VINCULADO",
                            "message", "Conta Google vinculada com sucesso.",
                            "googleVinculado", true,
                            "possuiSenha", true
                    ));

        } catch (IllegalArgumentException e) {

            return ResponseEntity.badRequest()
                    .cacheControl(CacheControl.noStore())
                    .body(Map.of(
                            "status", "VINCULACAO_INVALIDA",
                            "message", e.getMessage()
                    ));

        } catch (DataIntegrityViolationException e) {

            return ResponseEntity.status(HttpStatus.CONFLICT)
                    .cacheControl(CacheControl.noStore())
                    .body(Map.of(
                            "status", "CONFLITO_VINCULACAO",
                            "message", "Esta conta Google ja possui uma vinculacao."
                    ));

        } catch (Exception e) {

            return ResponseEntity.status(
                            HttpStatus.INTERNAL_SERVER_ERROR)
                    .cacheControl(CacheControl.noStore())
                    .body(Map.of(
                            "status", "ERRO_INTERNO",
                            "message", "Nao foi possivel vincular a conta Google."
                    ));
        }
    }

    @org.springframework.security.access.prepost.PreAuthorize("isAuthenticated()")
    @PostMapping("/desvincular")
    public ResponseEntity<?> desvincular(
            @RequestBody GoogleDesvinculacaoRequest request,
            org.springframework.security.core.Authentication authentication) {

        try {

            autenticacaoService.desvincularPeloPerfil(
                    authentication.getName(),
                    request.senha()
            );

            return ResponseEntity.ok()
                    .cacheControl(CacheControl.noStore())
                    .body(Map.of(
                            "status", "DESVINCULADO",
                            "message", "Conta Google desvinculada com sucesso.",
                            "googleVinculado", false,
                            "possuiSenha", true
                    ));

        } catch (IllegalArgumentException e) {

            return ResponseEntity.badRequest()
                    .cacheControl(CacheControl.noStore())
                    .body(Map.of(
                            "status", "DESVINCULACAO_INVALIDA",
                            "message", e.getMessage()
                    ));

        } catch (Exception e) {

            return ResponseEntity.status(
                            HttpStatus.INTERNAL_SERVER_ERROR)
                    .cacheControl(CacheControl.noStore())
                    .body(Map.of(
                            "status", "ERRO_INTERNO",
                            "message", "Não foi possível desvincular a conta Google."
                    ));
        }
    }

    @PostMapping("/login")
    public ResponseEntity<?> login(
            @RequestBody GoogleLoginRequest request) {

        try {

            GoogleAutenticacaoResultadoDTO resultado =
                    autenticacaoService.autenticar(
                            request.credential(),
                            request.senha()
                    );

            if (resultado.cliente() == null) {

                HttpStatus status = switch (resultado.status()) {
                    case "VINCULACAO_NECESSARIA",
                         "CONFLITO_VINCULACAO" -> HttpStatus.CONFLICT;
                    case "CONTA_INATIVA" -> HttpStatus.FORBIDDEN;
                    case "SENHA_INVALIDA" -> HttpStatus.UNAUTHORIZED;
                    default -> HttpStatus.BAD_REQUEST;
                };

                return ResponseEntity.status(status)
                        .cacheControl(CacheControl.noStore())
                        .body(Map.of(
                                "status", resultado.status(),
                                "message", resultado.mensagem()
                        ));
            }

            Cliente cliente = resultado.cliente();

            Map<String, Object> claims = new HashMap<>();

            claims.put("userId", cliente.getId());
            claims.put("perfil", cliente.getPerfil());
            claims.put("nome", cliente.getNome());

            String token = jwtService.generateToken(
                    cliente.getId(),
                    cliente.getVersaoAutenticacao(),
                    claims
            );

            Map<String, Object> response = new HashMap<>();

            response.put("token", token);
            response.put("user", cliente);
            response.put("expiresIn", 86400000);
            response.put("status", resultado.status());
            response.put("message", resultado.mensagem());

            logService.salvarLog(new Log(
                    cliente.getId(),
                    cliente.getNome(),
                    "login_google",
                    "Login realizado com Google",
                    "success"
            ));

            return ResponseEntity.ok()
                    .cacheControl(CacheControl.noStore())
                    .body(response);

        } catch (IllegalArgumentException e) {

            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .cacheControl(CacheControl.noStore())
                    .body(Map.of(
                            "status", "CREDENCIAL_INVALIDA",
                            "message", e.getMessage()
                    ));

        } catch (DataIntegrityViolationException e) {

            return ResponseEntity.status(HttpStatus.CONFLICT)
                    .cacheControl(CacheControl.noStore())
                    .body(Map.of(
                            "status", "CONFLITO_CADASTRO",
                            "message",
                            "Nao foi possivel concluir a autenticacao. Tente novamente."
                    ));

        } catch (Exception e) {

            return ResponseEntity.status(
                            HttpStatus.INTERNAL_SERVER_ERROR)
                    .cacheControl(CacheControl.noStore())
                    .body(Map.of(
                            "status", "ERRO_INTERNO",
                            "message",
                            "Nao foi possivel concluir a autenticacao Google."
                    ));
        }
    }
}