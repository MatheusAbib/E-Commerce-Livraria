package com.biblioteca.biblioteca_online.dto;

import com.biblioteca.biblioteca_online.model.Cliente;

public record GoogleAutenticacaoResultadoDTO(
        String status,
        String mensagem,
        Cliente cliente
) {
}