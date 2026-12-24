package com.delrey.config;

import jakarta.mail.internet.MimeMessage;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.javamail.JavaMailSenderImpl;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Service;

import java.nio.charset.StandardCharsets;
import java.util.Properties;

@Service
public class EmailService {

    private static final Logger log = LoggerFactory.getLogger(EmailService.class);

    @Value("${spring.mail.host:smtp.gmail.com}")
    private String mailHost;

    @Value("${spring.mail.port:587}")
    private int mailPort;

    @Value("${spring.mail.username:}")
    private String mailUsername;

    @Value("${spring.mail.password:}")
    private String mailPassword;

    public boolean isConfigured() {
        return mailUsername != null && !mailUsername.isBlank()
                && mailPassword != null && !mailPassword.isBlank();
    }

    private JavaMailSenderImpl createMailSender() {
        JavaMailSenderImpl sender = new JavaMailSenderImpl();
        sender.setHost(mailHost);
        sender.setPort(mailPort);
        sender.setUsername(mailUsername.trim());
        // Remove espaços que o Google exibe nas Senhas de App (ex: "abcd efgh ijkl mnop")
        sender.setPassword(mailPassword.replaceAll("\\s+", ""));
        sender.setDefaultEncoding(StandardCharsets.UTF_8.name());

        Properties props = sender.getJavaMailProperties();
        props.put("mail.transport.protocol", "smtp");
        props.put("mail.smtp.auth", "true");
        props.put("mail.smtp.starttls.enable", "true");
        props.put("mail.smtp.starttls.required", "true");
        props.put("mail.smtp.connectiontimeout", "10000");
        props.put("mail.smtp.timeout", "10000");
        props.put("mail.smtp.writetimeout", "10000");
        return sender;
    }

    public void enviarCodigoVerificacao(String destino, String nome, String codigo) {
        String assunto = "DRM — Código de verificação: " + codigo;
        String html = montarHtmlEmail(
                "Confirme seu cadastro no DRM",
                "Olá, " + escaparHtml(nome) + "!",
                "Use o código abaixo para confirmar seu e-mail e ativar sua conta no <strong>DRM — Gestão Veicular</strong>:",
                codigo,
                "Este código expira em 15 minutos. Se você não solicitou este cadastro, basta ignorar este e-mail."
        );
        enviarHtml(destino, assunto, html, codigo);
    }

    public void enviarCodigoRecuperacaoSenha(String destino, String nome, String codigo) {
        String assunto = "DRM — Recuperação de senha: " + codigo;
        String html = montarHtmlEmail(
                "Recuperação de senha",
                "Olá, " + escaparHtml(nome) + "!",
                "Recebemos um pedido para redefinir sua senha no <strong>DRM</strong>. Use o código abaixo para criar uma nova senha:",
                codigo,
                "Este código expira em 15 minutos. Se você não pediu a alteração, ignore este e-mail com segurança."
        );
        enviarHtml(destino, assunto, html, codigo);
    }

    private void enviarHtml(String destino, String assunto, String html, String codigo) {
        if (!isConfigured()) {
            log.warn("Gmail SMTP não configurado (MAIL_USERNAME / MAIL_PASSWORD vazios). E-mail para {} NÃO enviado. Código gerado para testes locais: {}", destino, codigo);
            throw new IllegalStateException("Serviço de e-mail (Gmail SMTP) ainda não configurado no servidor.");
        }

        try {
            JavaMailSenderImpl sender = createMailSender();
            MimeMessage mimeMessage = sender.createMimeMessage();
            MimeMessageHelper helper = new MimeMessageHelper(mimeMessage, true, StandardCharsets.UTF_8.name());
            helper.setFrom(mailUsername.trim(), "DRM — Gestão Veicular");
            helper.setTo(destino);
            helper.setSubject(assunto);
            helper.setText(html, true);

            sender.send(mimeMessage);
            log.info("E-mail '{}' enviado com sucesso para {}", assunto, destino);
        } catch (Exception e) {
            log.error("Falha ao enviar e-mail via Gmail SMTP para {}: {}", destino, e.getMessage());
            throw new RuntimeException("Não foi possível enviar o e-mail de verificação. Verifique a configuração do Gmail SMTP.", e);
        }
    }

    private String montarHtmlEmail(String titulo, String saudacao, String mensagem, String codigo, String rodape) {
        return """
            <!DOCTYPE html>
            <html lang="pt-BR">
            <body style="margin:0;padding:0;background-color:#0a0a12;font-family:Inter,Arial,sans-serif;color:#e5e7eb;">
              <table width="100%%" cellpadding="0" cellspacing="0" style="background-color:#0a0a12;padding:32px 16px;">
                <tr>
                  <td align="center">
                    <table width="100%%" cellpadding="0" cellspacing="0" style="max-width:480px;background-color:#131322;border:1px solid #3b1464;border-radius:16px;padding:32px;">
                      <tr>
                        <td align="center" style="padding-bottom:20px;">
                          <div style="display:inline-block;padding:10px 22px;border-radius:12px;background-color:#2e1065;border:1px solid #7e22ce;font-size:22px;font-weight:800;letter-spacing:3px;color:#ffffff;">
                            DR<span style="color:#c084fc;">M</span>
                          </div>
                        </td>
                      </tr>
                      <tr>
                        <td align="center" style="padding-bottom:12px;">
                          <h1 style="margin:0;font-size:20px;color:#ffffff;">%s</h1>
                        </td>
                      </tr>
                      <tr>
                        <td style="font-size:14px;line-height:1.6;color:#d1d5db;padding-bottom:20px;">
                          <p style="margin:0 0 10px 0;">%s</p>
                          <p style="margin:0;">%s</p>
                        </td>
                      </tr>
                      <tr>
                        <td align="center" style="padding:16px 0 24px 0;">
                          <div style="display:inline-block;padding:16px 32px;border-radius:12px;background-color:#0a0a12;border:2px solid #9333ea;font-size:32px;font-weight:800;letter-spacing:10px;color:#c084fc;">
                            %s
                          </div>
                        </td>
                      </tr>
                      <tr>
                        <td style="font-size:12px;line-height:1.5;color:#9ca3af;border-top:1px solid #2e1065;padding-top:16px;text-align:center;">
                          %s
                        </td>
                      </tr>
                    </table>
                  </td>
                </tr>
              </table>
            </body>
            </html>
            """.formatted(titulo, saudacao, mensagem, codigo, rodape);
    }

    private String escaparHtml(String texto) {
        if (texto == null) return "";
        return texto
                .replace("&", "&amp;")
                .replace("<", "&lt;")
                .replace(">", "&gt;")
                .replace("\"", "&quot;");
    }
}
