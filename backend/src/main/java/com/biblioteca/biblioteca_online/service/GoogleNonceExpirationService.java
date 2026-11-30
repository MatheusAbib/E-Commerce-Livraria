package com.biblioteca.biblioteca_online.service;

import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

@Service
public class GoogleNonceExpirationService {

    private final GoogleNonceService nonceService;

    public GoogleNonceExpirationService(
            GoogleNonceService nonceService) {
        this.nonceService = nonceService;
    }

    @Scheduled(fixedDelay = 300000, initialDelay = 300000)
    public void removerNoncesExpirados() {
        nonceService.limparNoncesExpirados();
    }
}