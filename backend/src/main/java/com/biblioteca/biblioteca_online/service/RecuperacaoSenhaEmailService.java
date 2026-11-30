package com.biblioteca.biblioteca_online.service;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.util.HtmlUtils;

import java.net.URI;

@Service
public class RecuperacaoSenhaEmailService {

    private final BrevoEmailService brevoEmailService;
    private final String frontendUrl;
    private final long expiracaoMinutos;

    public RecuperacaoSenhaEmailService(
            BrevoEmailService brevoEmailService,
            @Value("${livraria.frontend-url}") String frontendUrl,
            @Value("${recuperacao.senha.expiracao-minutos:30}") long expiracaoMinutos) {

        this.brevoEmailService = brevoEmailService;
        this.expiracaoMinutos = expiracaoMinutos;

        URI uri = URI.create(frontendUrl.trim());

        boolean ambienteLocal =
                "localhost".equalsIgnoreCase(uri.getHost())
                || "127.0.0.1".equals(uri.getHost());

        boolean protocoloValido =
                "https".equalsIgnoreCase(uri.getScheme())
                || (ambienteLocal
                    && "http".equalsIgnoreCase(uri.getScheme()));

        if (!protocoloValido
                || uri.getHost() == null
                || uri.getUserInfo() != null
                || uri.getQuery() != null
                || uri.getFragment() != null) {

            throw new IllegalStateException(
                    "URL do frontend inválida."
            );
        }

        this.frontendUrl = frontendUrl.trim()
                .replaceAll("/+$", "");
    }

    public void enviarEmail(
            String nome,
            String email,
            String token,
            boolean possuiSenha) {

        if (token == null
                || !token.matches("[A-Za-z0-9_-]{43}")) {

            throw new IllegalArgumentException(
                    "Token de recuperação inválido."
            );
        }

        String nomeCliente =
                nome == null || nome.isBlank()
                        ? "Cliente"
                        : nome;

        String link = frontendUrl
                + "/redefinir-senha#token="
                + token;

        String titulo = possuiSenha
                ? "Redefina sua senha"
                : "Crie sua senha";

        String assunto = possuiSenha
                ? "Livraria Online - Recuperação de senha"
                : "Livraria Online - Criação de senha";

        String descricao = possuiSenha
                ? "Recebemos uma solicitação para redefinir a senha da sua conta na Livraria Online."
                : "Recebemos uma solicitação para criar uma senha de acesso à sua conta na Livraria Online.";

        String textoBotao = possuiSenha
                ? "Redefinir minha senha"
                : "Criar minha senha";

        String mensagemGoogle = possuiSenha
                ? ""
                : "Sua conta continuará vinculada ao Google. Você poderá acessar a plataforma pelos dois métodos.";

        String blocoGoogle = possuiSenha
                ? ""
                : "<p style=\"font-size:14px;line-height:1.7;color:#475569;\">"
                    + HtmlUtils.htmlEscape(mensagemGoogle)
                    + "</p>";

        String conteudoHtml = """
                <!DOCTYPE html>
                <html lang="pt-BR">
                <head>
                    <meta charset="UTF-8">
                    <meta name="viewport" content="width=device-width, initial-scale=1.0">
                    <title>%s</title>
                </head>
                <body style="margin:0;padding:0;background:#f1f3f5;font-family:Arial,Helvetica,sans-serif;">
                    <table role="presentation" width="100%%" cellspacing="0" cellpadding="0" style="background:#f1f3f5;">
                        <tr>
                            <td align="center" style="padding:32px 12px;">
                                <table role="presentation" width="100%%" cellspacing="0" cellpadding="0" style="max-width:560px;background:#ffffff;border:1px solid #dce1e6;border-radius:10px;overflow:hidden;">
                                    <tr>
                                        <td align="center" style="background:#253041;padding:32px 24px;">
                                            <h1 style="margin:0;color:#ffffff;font-size:27px;font-weight:700;">
                                                Livraria Online
                                            </h1>
                                            <p style="margin:10px 0 0;color:#cbd5e1;font-size:11px;letter-spacing:2px;">
                                                SEGURANÇA DA CONTA
                                            </p>
                                        </td>
                                    </tr>
                                    <tr>
                                        <td style="padding:32px 28px;color:#253041;">
                                            <h2 style="margin:0 0 24px;font-size:24px;">
                                                %s
                                            </h2>
                                            <p style="font-size:16px;font-weight:600;">
                                                Olá, %s!
                                            </p>
                                            <p style="font-size:14px;line-height:1.7;color:#475569;">
                                                %s
                                            </p>
                                            <p style="font-size:14px;line-height:1.7;color:#475569;">
                                                Para continuar, utilize o botão abaixo.
                                            </p>
                                            <table role="presentation" width="100%%" cellspacing="0" cellpadding="0">
                                                <tr>
                                                    <td align="center" style="padding:16px 0 24px;">
                                                        <a href="%s" style="display:inline-block;background:#253041;color:#ffffff;padding:16px 28px;border-radius:6px;text-decoration:none;font-size:15px;font-weight:600;">
                                                            %s
                                                        </a>
                                                    </td>
                                                </tr>
                                            </table>
                                            <div style="padding:18px;background:#f4f5f7;border:1px solid #dce1e6;border-radius:6px;">
                                                <p style="margin:0 0 8px;font-size:14px;font-weight:700;color:#253041;">
                                                    Validade de %d minutos
                                                </p>
                                                <p style="margin:0;font-size:13px;line-height:1.6;color:#475569;">
                                                    Por segurança, este link pode ser utilizado apenas uma vez.
                                                </p>
                                            </div>
                                            %s
                                            <p style="margin:24px 0;font-size:14px;line-height:1.7;color:#475569;">
                                                Se você não realizou esta solicitação, ignore este e-mail. Nenhuma alteração será realizada na sua conta.
                                            </p>
                                            <div style="border-top:1px solid #e2e8f0;padding-top:20px;">
                                                <p style="font-size:12px;line-height:1.6;color:#64748b;">
                                                    Caso o botão não funcione, copie e cole o endereço abaixo no seu navegador.
                                                </p>
                                                <p style="font-size:12px;line-height:1.6;word-break:break-all;">
                                                    <a href="%s" style="color:#365a8c;">%s</a>
                                                </p>
                                            </div>
                                        </td>
                                    </tr>
                                    <tr>
                                        <td align="center" style="background:#f8f9fa;border-top:1px solid #e2e8f0;padding:24px;">
                                            <p style="margin:0 0 8px;color:#253041;font-size:14px;font-weight:600;">
                                                Livraria Online
                                            </p>
                                            <p style="margin:0;color:#64748b;font-size:11px;">
                                                Mensagem automática. Não responda a este e-mail.
                                            </p>
                                        </td>
                                    </tr>
                                </table>
                            </td>
                        </tr>
                    </table>
                </body>
                </html>
                """.formatted(
                        HtmlUtils.htmlEscape(titulo),
                        HtmlUtils.htmlEscape(titulo),
                        HtmlUtils.htmlEscape(nomeCliente),
                        HtmlUtils.htmlEscape(descricao),
                        HtmlUtils.htmlEscape(link),
                        HtmlUtils.htmlEscape(textoBotao),
                        expiracaoMinutos,
                        blocoGoogle,
                        HtmlUtils.htmlEscape(link),
                        HtmlUtils.htmlEscape(link)
                );

        String conteudoTexto = """
                LIVRARIA ONLINE

                %s

                Olá, %s!

                %s

                Para continuar, acesse:

                %s

                Este link possui validade de %d minutos
                e pode ser utilizado apenas uma vez.

                %s

                Se você não realizou esta solicitação,
                ignore este e-mail.

                Livraria Online
                Mensagem automática.
                """.formatted(
                        titulo,
                        nomeCliente,
                        descricao,
                        link,
                        expiracaoMinutos,
                        mensagemGoogle
                );

        brevoEmailService.enviarEmail(
                email,
                nomeCliente,
                assunto,
                conteudoHtml,
                conteudoTexto
        );
    }
}