package com.biblioteca.biblioteca_online.dto;

public record RedefinicaoSenhaDTO(
        String token,
        String senha,
        String confirmacaoSenha
) {}