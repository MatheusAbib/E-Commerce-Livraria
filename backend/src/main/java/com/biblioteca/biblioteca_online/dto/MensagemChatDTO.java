package com.biblioteca.biblioteca_online.dto;

import com.biblioteca.biblioteca_online.model.MensagemChat;
import java.time.LocalDateTime;

public record MensagemChatDTO(
    Long id,
    Long clienteId,
    Long pedidoId,
    String mensagem,
    Boolean doAdmin,
    Boolean lida,
    Boolean atendimentoAtivo,
    LocalDateTime dataEnvio,
    LocalDateTime dataEncerramento
) {
    public static MensagemChatDTO from(MensagemChat m) {
        return new MensagemChatDTO(
            m.getId(),
            m.getCliente() != null ? m.getCliente().getId() : null,
            m.getPedido() != null ? m.getPedido().getId() : null,
            m.getMensagem(),
            m.isDoAdmin(),
            m.isLida(),
            m.isAtendimentoAtivo(),
            m.getDataEnvio(),
            m.getDataEncerramento()
        );
    }
}