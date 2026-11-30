package com.biblioteca.biblioteca_online.config;

import com.biblioteca.biblioteca_online.service.AutenticacaoRateLimitService;
import com.fasterxml.jackson.databind.ObjectMapper;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.Map;

public class AutenticacaoRateLimitFilter
        extends OncePerRequestFilter {

    private final AutenticacaoRateLimitService rateLimitService;

    private final ObjectMapper objectMapper =
            new ObjectMapper();

    private record Regra(
            String operacao,
            int limite,
            long intervaloSegundos
    ) {
    }

    public AutenticacaoRateLimitFilter(
            AutenticacaoRateLimitService rateLimitService) {

        this.rateLimitService = rateLimitService;
    }

    private Regra obterRegra(String caminho) {

        if (caminho.matches("/api/clientes/[0-9]+/change-password")) {
            return new Regra("alteracao-senha", 5, 60);
        }

        return switch (caminho) {

            case "/api/clientes/login" ->
                    new Regra("login", 10, 60);

            case "/api/clientes/google/login" ->
                    new Regra("google-login", 10, 60);

            case "/api/clientes/google/vincular" ->
                    new Regra("google-vincular", 5, 60);

            case "/api/clientes/google/desvincular" ->
                    new Regra("google-desvincular", 5, 60);

            case "/api/clientes/google/nonce" ->
                    new Regra("google-nonce", 20, 60);

            case "/api/clientes" ->
                    new Regra("cadastro", 5, 300);

            case "/api/clientes/recuperacao-senha/solicitar" ->
                    new Regra("recuperacao-solicitar", 5, 300);

            case "/api/clientes/recuperacao-senha/validar" ->
                    new Regra("recuperacao-validar", 20, 60);

            case "/api/clientes/recuperacao-senha/redefinir" ->
                    new Regra("recuperacao-redefinir", 5, 60);

            default -> null;
        };
    }

    @Override
    protected void doFilterInternal(
            HttpServletRequest request,
            HttpServletResponse response,
            FilterChain filterChain)
            throws ServletException, IOException {

        if (!"POST".equalsIgnoreCase(
                request.getMethod())) {

            filterChain.doFilter(request, response);
            return;
        }

        String caminho = request.getServletPath();

        Regra regra = obterRegra(caminho);

        if (regra == null) {
            filterChain.doFilter(request, response);
            return;
        }

        String ip = request.getRemoteAddr();

        String chave = regra.operacao() + ":" + ip;

        AutenticacaoRateLimitService.Resultado resultado =
                rateLimitService.verificar(
                        chave,
                        regra.limite(),
                        regra.intervaloSegundos()
                );

        if (resultado.permitido()) {
            filterChain.doFilter(request, response);
            return;
        }

        response.setStatus(429);
        response.setContentType("application/json");
        response.setCharacterEncoding("UTF-8");
        response.setHeader("Cache-Control", "no-store");

        response.setHeader(
                "Retry-After",
                String.valueOf(resultado.aguardarSegundos())
        );

        objectMapper.writeValue(
                response.getWriter(),
                Map.of(
                        "status", "LIMITE_EXCEDIDO",
                        "message",
                        "Muitas tentativas. Aguarde antes de tentar novamente.",
                        "retryAfter",
                        resultado.aguardarSegundos()
                )
        );
    }
}