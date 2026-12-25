package com.delrey.api;

import com.delrey.config.CustomUserDetailsService;
import com.delrey.config.EmailService;
import com.delrey.config.JwtService;
import com.delrey.usuario.Usuario;
import com.delrey.usuario.UsuarioRepository;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.DisabledException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.bind.annotation.*;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.regex.Pattern;

@RestController
@RequestMapping("/api")
public class AuthApiController {

    private static final Pattern USERNAME_PATTERN = Pattern.compile("^[a-zA-Z0-9._-]{3,40}$");
    private static final Pattern EMAIL_PATTERN = Pattern.compile("^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$");
    private static final SecureRandom SECURE_RANDOM = new SecureRandom();
    private static final int CODE_EXPIRY_MINUTES = 15;
    private static final int RESEND_COOLDOWN_SECONDS = 60;
    private static final int MAX_CODE_ATTEMPTS = 5;

    private final Map<String, AtomicInteger> codeAttemptCounters = new ConcurrentHashMap<>();

    private boolean constantTimeEquals(String a, String b) {
        if (a == null || b == null) return false;
        return MessageDigest.isEqual(a.getBytes(StandardCharsets.UTF_8), b.getBytes(StandardCharsets.UTF_8));
    }

    private int incrementCodeAttempt(String key) {
        if (codeAttemptCounters.size() > 1000) {
            codeAttemptCounters.clear();
        }
        return codeAttemptCounters.computeIfAbsent(key, k -> new AtomicInteger(0)).incrementAndGet();
    }

    private final AuthenticationManager authenticationManager;
    private final JwtService jwtService;
    private final UsuarioRepository usuarioRepository;
    private final PasswordEncoder passwordEncoder;
    private final EmailService emailService;
    private final CustomUserDetailsService customUserDetailsService;

    public AuthApiController(AuthenticationManager authenticationManager,
                             JwtService jwtService,
                             UsuarioRepository usuarioRepository,
                             PasswordEncoder passwordEncoder,
                             EmailService emailService,
                             CustomUserDetailsService customUserDetailsService) {
        this.authenticationManager = authenticationManager;
        this.jwtService = jwtService;
        this.usuarioRepository = usuarioRepository;
        this.passwordEncoder = passwordEncoder;
        this.emailService = emailService;
        this.customUserDetailsService = customUserDetailsService;
    }

    public record LoginRequest(String username, String password) {}
    public record RegisterRequest(String nome, String username, String email, String password) {}
    public record VerifyEmailRequest(String email, String codigo) {}
    public record ResendCodeRequest(String email) {}
    public record ForgotPasswordRequest(String email) {}
    public record ResetPasswordRequest(String email, String codigo, String novaSenha) {}

    private String gerarCodigo6Digitos() {
        int num = SECURE_RANDOM.nextInt(900000) + 100000;
        return String.valueOf(num);
    }

    @PostMapping("/auth/login")
    public ResponseEntity<Map<String, Object>> loginJson(@RequestBody LoginRequest req) {
        try {
            Authentication auth = authenticationManager.authenticate(
                    new UsernamePasswordAuthenticationToken(req.username(), req.password())
            );
            String token = jwtService.generateToken(auth.getName());
            Map<String, Object> body = new LinkedHashMap<>();
            body.put("status", "ok");
            body.put("username", auth.getName());
            body.put("token", token);
            body.put("expiresIn", jwtService.getJwtExpirationMs() / 1000);
            return ResponseEntity.ok(body);
        } catch (DisabledException e) {
            String login = req.username() != null ? req.username().trim() : "";
            String email = usuarioRepository.findByUsernameIgnoreCaseOrEmailIgnoreCase(login, login)
                    .map(Usuario::getEmail)
                    .orElse("");
            Map<String, Object> error = new LinkedHashMap<>();
            error.put("error", "E-mail ainda não verificado. Confirme o código enviado para seu e-mail.");
            error.put("needsVerification", true);
            error.put("email", email);
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body(error);
        } catch (Exception e) {
            Map<String, Object> error = new LinkedHashMap<>();
            error.put("error", "Usuário ou senha incorretos");
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(error);
        }
    }

    @PostMapping("/auth/register")
    public ResponseEntity<Map<String, Object>> register(@RequestBody RegisterRequest req) {
        String nome = req.nome() != null ? req.nome().trim() : "";
        String username = req.username() != null ? req.username().trim().toLowerCase() : "";
        String email = req.email() != null ? req.email().trim().toLowerCase() : "";
        String password = req.password() != null ? req.password() : "";

        if (nome.length() < 2) {
            return badRequest("Informe seu nome completo (mínimo 2 caracteres).");
        }
        if (!USERNAME_PATTERN.matcher(username).matches()) {
            return badRequest("Usuário deve ter entre 3 e 40 caracteres (letras, números, ponto, traço ou underline).");
        }
        if (!EMAIL_PATTERN.matcher(email).matches()) {
            return badRequest("Informe um e-mail válido.");
        }
        if (password.length() < 6) {
            return badRequest("A senha deve ter pelo menos 6 caracteres.");
        }
        if (customUserDetailsService.isLegacyUsername(username)) {
            return conflict("Este nome de usuário já está em uso.");
        }

        Optional<Usuario> existentePorEmail = usuarioRepository.findByEmailIgnoreCase(email);
        Optional<Usuario> existentePorUser = usuarioRepository.findByUsernameIgnoreCase(username);

        if (existentePorEmail.isPresent() && existentePorEmail.get().isEmailVerificado()) {
            return conflict("Já existe uma conta verificada cadastrada com este e-mail.");
        }
        if (existentePorUser.isPresent()) {
            Usuario u = existentePorUser.get();
            if (u.isEmailVerificado() || !u.getEmail().equalsIgnoreCase(email)) {
                return conflict("Este nome de usuário já está em uso.");
            }
        }

        // Reutiliza cadastro pendente (não verificado) do mesmo e-mail para não travar o usuário
        Usuario usuario = existentePorEmail.orElseGet(Usuario::new);
        String codigo = gerarCodigo6Digitos();
        LocalDateTime agora = LocalDateTime.now();

        usuario.setNome(nome);
        usuario.setUsername(username);
        usuario.setEmail(email);
        usuario.setPasswordHash(passwordEncoder.encode(password));
        usuario.setEmailVerificado(false);
        usuario.setCodigoVerificacao(codigo);
        usuario.setCodigoVerificacaoExpiraEm(agora.plusMinutes(CODE_EXPIRY_MINUTES));
        usuario.setCodigoEnviadoEm(agora);

        usuarioRepository.save(usuario);

        try {
            emailService.enviarCodigoVerificacao(email, nome, codigo);
        } catch (IllegalStateException e) {
            return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE)
                    .body(Map.of("error", e.getMessage()));
        } catch (Exception e) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(Map.of("error", "Conta criada, mas houve falha ao enviar o e-mail pelo Gmail. Tente reenviar o código."));
        }

        Map<String, Object> body = new LinkedHashMap<>();
        body.put("status", "pending_verification");
        body.put("email", email);
        body.put("username", username);
        body.put("message", "Enviamos um código de 6 dígitos para " + email + ".");
        return ResponseEntity.status(HttpStatus.CREATED).body(body);
    }

    @PostMapping("/auth/verify-email")
    public ResponseEntity<Map<String, Object>> verifyEmail(@RequestBody VerifyEmailRequest req) {
        String email = req.email() != null ? req.email().trim().toLowerCase() : "";
        String codigo = req.codigo() != null ? req.codigo().trim() : "";

        if (email.isBlank() || codigo.isBlank()) {
            return badRequest("Informe o e-mail e o código de 6 dígitos.");
        }

        Optional<Usuario> opt = usuarioRepository.findByEmailIgnoreCase(email);
        if (opt.isEmpty()) {
            return badRequest("Cadastro não encontrado para este e-mail.");
        }

        Usuario usuario = opt.get();
        if (usuario.isEmailVerificado()) {
            String token = jwtService.generateToken(usuario.getUsername());
            Map<String, Object> body = new LinkedHashMap<>();
            body.put("status", "verified");
            body.put("token", token);
            body.put("username", usuario.getUsername());
            body.put("email", usuario.getEmail());
            body.put("expiresIn", jwtService.getJwtExpirationMs() / 1000);
            return ResponseEntity.ok(body);
        }

        if (usuario.getCodigoVerificacaoExpiraEm() == null || LocalDateTime.now().isAfter(usuario.getCodigoVerificacaoExpiraEm())) {
            return badRequest("Este código expirou. Clique em 'Reenviar código' para receber um novo.");
        }

        String attemptKey = "verify:" + usuario.getEmail().toLowerCase();
        if (!constantTimeEquals(usuario.getCodigoVerificacao(), codigo)) {
            if (incrementCodeAttempt(attemptKey) >= MAX_CODE_ATTEMPTS) {
                usuario.setCodigoVerificacao(null);
                usuario.setCodigoVerificacaoExpiraEm(null);
                usuarioRepository.save(usuario);
                codeAttemptCounters.remove(attemptKey);
                return ResponseEntity.status(HttpStatus.TOO_MANY_REQUESTS)
                        .body(Map.of("error", "Muitas tentativas incorretas. Clique em 'Reenviar código' para gerar um novo."));
            }
            return badRequest("Código inválido. Confira o número enviado para seu e-mail.");
        }

        codeAttemptCounters.remove(attemptKey);

        usuario.setEmailVerificado(true);
        usuario.setCodigoVerificacao(null);
        usuario.setCodigoVerificacaoExpiraEm(null);
        usuarioRepository.save(usuario);

        String token = jwtService.generateToken(usuario.getUsername());
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("status", "verified");
        body.put("token", token);
        body.put("username", usuario.getUsername());
        body.put("email", usuario.getEmail());
        body.put("expiresIn", jwtService.getJwtExpirationMs() / 1000);
        return ResponseEntity.ok(body);
    }

    @PostMapping("/auth/resend-code")
    public ResponseEntity<Map<String, Object>> resendCode(@RequestBody ResendCodeRequest req) {
        String email = req.email() != null ? req.email().trim().toLowerCase() : "";
        if (email.isBlank()) {
            return badRequest("Informe o e-mail.");
        }

        Optional<Usuario> opt = usuarioRepository.findByEmailIgnoreCase(email);
        if (opt.isEmpty()) {
            return badRequest("Nenhum cadastro pendente encontrado para este e-mail.");
        }

        Usuario usuario = opt.get();
        if (usuario.isEmailVerificado()) {
            return badRequest("Este e-mail já foi verificado. Você já pode fazer login.");
        }

        LocalDateTime agora = LocalDateTime.now();
        if (usuario.getCodigoEnviadoEm() != null) {
            long seg = Duration.between(usuario.getCodigoEnviadoEm(), agora).getSeconds();
            if (seg < RESEND_COOLDOWN_SECONDS) {
                long restante = RESEND_COOLDOWN_SECONDS - seg;
                return ResponseEntity.status(HttpStatus.TOO_MANY_REQUESTS)
                        .body(Map.of("error", "Aguarde " + restante + "s para reenviar outro código."));
            }
        }

        String codigo = gerarCodigo6Digitos();
        usuario.setCodigoVerificacao(codigo);
        usuario.setCodigoVerificacaoExpiraEm(agora.plusMinutes(CODE_EXPIRY_MINUTES));
        usuario.setCodigoEnviadoEm(agora);
        usuarioRepository.save(usuario);

        try {
            emailService.enviarCodigoVerificacao(usuario.getEmail(), usuario.getNome(), codigo);
        } catch (IllegalStateException e) {
            return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE).body(Map.of("error", e.getMessage()));
        } catch (Exception e) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(Map.of("error", "Falha ao enviar o e-mail pelo Gmail. Tente novamente."));
        }

        return ResponseEntity.ok(Map.of(
                "status", "sent",
                "message", "Novo código enviado para " + usuario.getEmail() + "."
        ));
    }

    @PostMapping("/auth/forgot-password")
    public ResponseEntity<Map<String, Object>> forgotPassword(@RequestBody ForgotPasswordRequest req) {
        String email = req.email() != null ? req.email().trim().toLowerCase() : "";
        if (!EMAIL_PATTERN.matcher(email).matches()) {
            return badRequest("Informe um e-mail válido.");
        }

        Optional<Usuario> opt = usuarioRepository.findByEmailIgnoreCase(email);
        if (opt.isPresent() && opt.get().isEmailVerificado()) {
            Usuario usuario = opt.get();
            String codigo = gerarCodigo6Digitos();
            LocalDateTime agora = LocalDateTime.now();

            usuario.setTokenResetSenha(codigo);
            usuario.setTokenResetExpiraEm(agora.plusMinutes(CODE_EXPIRY_MINUTES));
            usuarioRepository.save(usuario);

            try {
                emailService.enviarCodigoRecuperacaoSenha(usuario.getEmail(), usuario.getNome(), codigo);
            } catch (IllegalStateException e) {
                return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE).body(Map.of("error", e.getMessage()));
            } catch (Exception e) {
                return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                        .body(Map.of("error", "Erro ao enviar e-mail de recuperação."));
            }
        }

        return ResponseEntity.ok(Map.of(
                "status", "sent",
                "message", "Se o e-mail estiver cadastrado, enviaremos um código de 6 dígitos para redefinir sua senha."
        ));
    }

    @PostMapping("/auth/reset-password")
    public ResponseEntity<Map<String, Object>> resetPassword(@RequestBody ResetPasswordRequest req) {
        String email = req.email() != null ? req.email().trim().toLowerCase() : "";
        String codigo = req.codigo() != null ? req.codigo().trim() : "";
        String novaSenha = req.novaSenha() != null ? req.novaSenha() : "";

        if (email.isBlank() || codigo.isBlank()) {
            return badRequest("Informe o e-mail e o código recebido.");
        }
        if (novaSenha.length() < 6) {
            return badRequest("A nova senha deve ter pelo menos 6 caracteres.");
        }

        Optional<Usuario> opt = usuarioRepository.findByEmailIgnoreCase(email);
        if (opt.isEmpty()) {
            return badRequest("Código inválido ou expirado.");
        }

        Usuario usuario = opt.get();
        if (usuario.getTokenResetExpiraEm() == null || LocalDateTime.now().isAfter(usuario.getTokenResetExpiraEm())) {
            return badRequest("Este código expirou. Solicite um novo código.");
        }

        String attemptKey = "reset:" + usuario.getEmail().toLowerCase();
        if (!constantTimeEquals(usuario.getTokenResetSenha(), codigo)) {
            if (incrementCodeAttempt(attemptKey) >= MAX_CODE_ATTEMPTS) {
                usuario.setTokenResetSenha(null);
                usuario.setTokenResetExpiraEm(null);
                usuarioRepository.save(usuario);
                codeAttemptCounters.remove(attemptKey);
                return ResponseEntity.status(HttpStatus.TOO_MANY_REQUESTS)
                        .body(Map.of("error", "Muitas tentativas incorretas. Solicite um novo código de recuperação."));
            }
            return badRequest("Código inválido.");
        }

        codeAttemptCounters.remove(attemptKey);

        usuario.setPasswordHash(passwordEncoder.encode(novaSenha));
        usuario.setTokenResetSenha(null);
        usuario.setTokenResetExpiraEm(null);
        usuarioRepository.save(usuario);

        return ResponseEntity.ok(Map.of(
                "status", "ok",
                "message", "Senha atualizada com sucesso! Agora você já pode entrar."
        ));
    }

    @GetMapping("/auth/me")
    public ResponseEntity<Map<String, Object>> me() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth != null && auth.isAuthenticated() && !"anonymousUser".equals(auth.getName())) {
            Map<String, Object> body = new LinkedHashMap<>();
            body.put("authenticated", true);
            body.put("username", auth.getName());
            usuarioRepository.findByUsernameIgnoreCase(auth.getName()).ifPresent(u -> {
                body.put("nome", u.getNome());
                body.put("email", u.getEmail());
            });
            return ResponseEntity.ok(body);
        }
        return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
    }

    private ResponseEntity<Map<String, Object>> badRequest(String msg) {
        return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(Map.of("error", msg));
    }

    private ResponseEntity<Map<String, Object>> conflict(String msg) {
        return ResponseEntity.status(HttpStatus.CONFLICT).body(Map.of("error", msg));
    }
}
