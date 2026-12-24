package com.delrey.usuario;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDateTime;

@Entity
@Table(name = "usuario")
@Getter
@Setter
public class Usuario {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, length = 50)
    private String username;

    @Column(nullable = false, unique = true, length = 150)
    private String email;

    @Column(nullable = false, length = 120)
    private String nome;

    @Column(name = "password_hash", nullable = false, length = 255)
    private String passwordHash;

    @Column(name = "email_verificado", nullable = false)
    private boolean emailVerificado = false;

    @Column(name = "codigo_verificacao", length = 10)
    private String codigoVerificacao;

    @Column(name = "codigo_verificacao_expira_em")
    private LocalDateTime codigoVerificacaoExpiraEm;

    @Column(name = "codigo_enviado_em")
    private LocalDateTime codigoEnviadoEm;

    @Column(name = "token_reset_senha", length = 10)
    private String tokenResetSenha;

    @Column(name = "token_reset_expira_em")
    private LocalDateTime tokenResetExpiraEm;

    @Column(name = "criado_em", nullable = false)
    private LocalDateTime criadoEm = LocalDateTime.now();
}
