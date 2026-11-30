package com.biblioteca.biblioteca_online.service;

import com.biblioteca.biblioteca_online.repository.RecuperacaoSenhaRepository;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.ZoneOffset;

@Service
public class RecuperacaoSenhaLimpezaService {

    private static final Logger logger =
            LoggerFactory.getLogger(
                    RecuperacaoSenhaLimpezaService.class
            );

    private final RecuperacaoSenhaRepository repository;

    @Value("${recuperacao.senha.retencao-horas:24}")
    private long retencaoHoras;

    public RecuperacaoSenhaLimpezaService(
            RecuperacaoSenhaRepository repository) {

        this.repository = repository;
    }

    @Scheduled(
            initialDelayString = "${recuperacao.senha.limpeza-atraso-ms:60000}",
            fixedDelayString = "${recuperacao.senha.limpeza-intervalo-ms:3600000}"
    )
    @Transactional
    public void limparTokensExpirados() {

        LocalDateTime limite =
                LocalDateTime.now(ZoneOffset.UTC)
                        .minusHours(Math.max(1L, retencaoHoras));

        int quantidade =
                repository.excluirExpirados(limite);

        if (quantidade > 0) {

            logger.info(
                    "Limpeza de recuperação de senha concluída. Registros removidos: {}",
                    quantidade
            );
        }
    }
}