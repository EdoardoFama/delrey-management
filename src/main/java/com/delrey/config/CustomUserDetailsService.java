package com.delrey.config;

import com.delrey.usuario.Usuario;
import com.delrey.usuario.UsuarioRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Lazy;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import java.util.Map;
import java.util.Optional;

@Service
public class CustomUserDetailsService implements UserDetailsService {

    private final UsuarioRepository usuarioRepository;
    private final PasswordEncoder passwordEncoder;

    @Value("${app.users.admin.username:delrey}")
    private String adminUsername;

    @Value("${app.users.admin.password:delrey123}")
    private String adminPassword;

    @Value("${app.users.kaio.username:kaiolucas}")
    private String kaioUsername;

    @Value("${app.users.kaio.password:aecproblematica}")
    private String kaioPassword;

    @Value("${app.users.tigo5x.username:tigo5x}")
    private String tigoUsername;

    @Value("${app.users.tigo5x.password:tigo5x123}")
    private String tigoPassword;

    @Value("${app.users.monza.username:monza}")
    private String monzaUsername;

    @Value("${app.users.monza.password:monza123}")
    private String monzaPassword;

    public CustomUserDetailsService(UsuarioRepository usuarioRepository, @Lazy PasswordEncoder passwordEncoder) {
        this.usuarioRepository = usuarioRepository;
        this.passwordEncoder = passwordEncoder;
    }

    private Map<String, String> getLegacyUsers() {
        return Map.of(
                adminUsername.toLowerCase(), adminPassword,
                kaioUsername.toLowerCase(), kaioPassword,
                tigoUsername.toLowerCase(), tigoPassword,
                monzaUsername.toLowerCase(), monzaPassword
        );
    }

    public boolean isLegacyUsername(String username) {
        if (username == null) return false;
        return getLegacyUsers().containsKey(username.trim().toLowerCase());
    }

    @Override
    public UserDetails loadUserByUsername(String loginInput) throws UsernameNotFoundException {
        if (loginInput == null || loginInput.isBlank()) {
            throw new UsernameNotFoundException("Usuário não informado");
        }
        String normalized = loginInput.trim();

        // 1. Procura na tabela de usuários (por username ou e-mail)
        Optional<Usuario> optUsuario = usuarioRepository.findByUsernameIgnoreCaseOrEmailIgnoreCase(normalized, normalized);
        if (optUsuario.isPresent()) {
            Usuario u = optUsuario.get();
            return User.withUsername(u.getUsername())
                    .password(u.getPasswordHash())
                    .disabled(!u.isEmailVerificado())
                    .roles("USER")
                    .build();
        }

        // 2. Fallback para as 4 contas legadas configuradas por variável de ambiente
        String lower = normalized.toLowerCase();
        String legacyPassword = getLegacyUsers().get(lower);
        if (legacyPassword != null) {
            return User.withUsername(lower)
                    .password(passwordEncoder.encode(legacyPassword))
                    .roles("USER")
                    .build();
        }

        throw new UsernameNotFoundException("Usuário não encontrado: " + normalized);
    }
}
