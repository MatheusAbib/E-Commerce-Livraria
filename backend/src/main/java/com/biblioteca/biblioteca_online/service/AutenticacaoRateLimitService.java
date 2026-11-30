package com.biblioteca.biblioteca_online.service;

import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import java.util.HashMap;
import java.util.Map;

@Service
public class AutenticacaoRateLimitService {

    private static final int MAX_REGISTROS = 50000;

    private final Map<String, Registro> registros =
            new HashMap<>();

    private record Registro(
            int quantidade,
            long expiraEm
    ) {
    }

    public record Resultado(
            boolean permitido,
            long aguardarSegundos
    ) {
    }

    public synchronized Resultado verificar(
            String chave,
            int limite,
            long intervaloSegundos) {

        long agora = System.currentTimeMillis();

        Registro registro = registros.get(chave);

        if (registro == null ||
                registro.expiraEm() <= agora) {

            if (registros.size() >= MAX_REGISTROS) {
                removerExpirados();

                if (registros.size() >= MAX_REGISTROS) {
                    return new Resultado(false, 60);
                }
            }

            registros.put(
                    chave,
                    new Registro(
                            1,
                            agora + intervaloSegundos * 1000
                    )
            );

            return new Resultado(true, 0);
        }

        if (registro.quantidade() >= limite) {

            long restante = Math.max(
                    1,
                    (registro.expiraEm() - agora + 999) / 1000
            );

            return new Resultado(false, restante);
        }

        registros.put(
                chave,
                new Registro(
                        registro.quantidade() + 1,
                        registro.expiraEm()
                )
        );

        return new Resultado(true, 0);
    }

    @Scheduled(fixedDelay = 60000)
    public synchronized void removerExpirados() {

        long agora = System.currentTimeMillis();

        registros.entrySet().removeIf(
                entrada -> entrada.getValue()
                        .expiraEm() <= agora
        );
    }
}