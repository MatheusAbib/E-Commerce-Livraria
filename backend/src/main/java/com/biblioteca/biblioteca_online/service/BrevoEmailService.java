package com.biblioteca.biblioteca_online.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientResponseException;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClientException;

import java.util.List;
import java.util.Map;

@Service
public class BrevoEmailService {

    private static final Logger logger =
            LoggerFactory.getLogger(BrevoEmailService.class);

    private final RestClient restClient;
    private final String senderEmail;
    private final String senderName;

    public BrevoEmailService(
            @Value("${brevo.api-key}") String apiKey,
            @Value("${brevo.api-url}") String apiUrl,
            @Value("${brevo.sender-email}") String senderEmail,
            @Value("${brevo.sender-name}") String senderName
    ) {
        if (apiKey == null || apiKey.isBlank()) {
            throw new IllegalStateException(
                    "A chave da API do Brevo não foi configurada."
            );
        }

        this.senderEmail = senderEmail;
        this.senderName = senderName;

        SimpleClientHttpRequestFactory requestFactory =
                new SimpleClientHttpRequestFactory();

        requestFactory.setConnectTimeout(5000);
        requestFactory.setReadTimeout(10000);

        this.restClient = RestClient.builder()
                .baseUrl(apiUrl)
                .requestFactory(requestFactory)
                .defaultHeader("api-key", apiKey)
                .defaultHeader("accept", MediaType.APPLICATION_JSON_VALUE)
                .build();
    }

    public void enviarEmail(
            String destinatarioEmail,
            String destinatarioNome,
            String assunto,
            String conteudoHtml,
            String conteudoTexto
    ) {
        if (destinatarioEmail == null || destinatarioEmail.isBlank()) {
            throw new IllegalArgumentException(
                    "O e-mail do destinatário é obrigatório."
            );
        }

        if (assunto == null || assunto.isBlank()) {
            throw new IllegalArgumentException(
                    "O assunto do e-mail é obrigatório."
            );
        }

        if (conteudoHtml == null || conteudoHtml.isBlank()
                || conteudoTexto == null || conteudoTexto.isBlank()) {
            throw new IllegalArgumentException(
                    "O conteúdo do e-mail é obrigatório."
            );
        }

        String nome = destinatarioNome == null
                || destinatarioNome.isBlank()
                ? destinatarioEmail
                : destinatarioNome;

        Map<String, Object> corpo = Map.of(
                "sender", Map.of(
                        "name", senderName,
                        "email", senderEmail
                ),
                "to", List.of(
                        Map.of(
                                "email", destinatarioEmail,
                                "name", nome
                        )
                ),
                "subject", assunto,
                "htmlContent", conteudoHtml,
                "textContent", conteudoTexto
        );

        try {
            restClient.post()
                    .uri("/smtp/email")
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(corpo)
                    .retrieve()
                    .toBodilessEntity();

            logger.info(
                    "Solicitação de envio de e-mail aceita pelo Brevo."
            );

        } catch (RestClientResponseException exception) {
            logger.error(
                    "Brevo recusou o envio. Status HTTP: {}",
                    exception.getStatusCode().value()
            );

            throw new IllegalStateException(
                    "Não foi possível enviar o e-mail."
            );

        } catch (ResourceAccessException exception) {
            logger.error(
                    "Falha de conexão ou tempo limite na API do Brevo."
            );

            throw new IllegalStateException(
                    "O serviço de e-mail está temporariamente indisponível."
            );

        } catch (RestClientException exception) {
            logger.error(
                    "Falha inesperada na comunicação com o Brevo."
            );

            throw new IllegalStateException(
                    "Não foi possível comunicar com o serviço de e-mail."
            );
        }
    }
}