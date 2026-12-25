package com.delrey.api;

import com.delrey.anexo.Anexo;
import com.delrey.anexo.AnexoRepository;
import com.delrey.carro.Carro;
import com.delrey.config.UserContextService;
import com.delrey.troca.Troca;
import com.delrey.troca.TrocaRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

@RestController
@RequestMapping("/api/anexos")
public class AnexoApiController {

    private static final long MAX_ATTACHMENT_BYTES = 10L * 1024 * 1024; // 10 MB
    private static final Set<String> ALLOWED_EXTENSIONS = Set.of(
            ".pdf", ".jpg", ".jpeg", ".png", ".webp", ".gif"
    );
    private static final Map<String, String> EXT_TO_MIME = Map.of(
            ".pdf", "application/pdf",
            ".jpg", "image/jpeg",
            ".jpeg", "image/jpeg",
            ".png", "image/png",
            ".webp", "image/webp",
            ".gif", "image/gif"
    );

    private final AnexoRepository anexoRepository;
    private final TrocaRepository trocaRepository;
    private final UserContextService userContextService;

    @Value("${app.upload-dir}")
    private String uploadDir;

    public AnexoApiController(AnexoRepository anexoRepository,
                              TrocaRepository trocaRepository,
                              UserContextService userContextService) {
        this.anexoRepository = anexoRepository;
        this.trocaRepository = trocaRepository;
        this.userContextService = userContextService;
    }

    record AnexoDto(Long id, Long trocaId, String tipo, String nomeArquivo, String descricao, LocalDateTime criadoEm) {}

    private AnexoDto toDto(Anexo a) {
        return new AnexoDto(a.getId(), a.getTroca().getId(), a.getTipo(),
                a.getNomeArquivo(), a.getDescricao(), a.getCriadoEm());
    }

    private Troca findOwnedTroca(Long trocaId) {
        Carro carro = userContextService.getCarroDoUsuarioAtual();
        Troca troca = trocaRepository.findById(trocaId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Troca não encontrada"));
        if (troca.getCarro() == null || !troca.getCarro().getId().equals(carro.getId())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Acesso negado à troca");
        }
        return troca;
    }

    private Anexo findOwnedAnexo(Long id) {
        String username = userContextService.getCurrentUsername();
        Anexo anexo = anexoRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Anexo não encontrado"));
        if (anexo.getTroca() == null
                || anexo.getTroca().getCarro() == null
                || !username.equals(anexo.getTroca().getCarro().getUsuario())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Acesso negado ao anexo");
        }
        return anexo;
    }

    private Path resolveSafePath(Path baseDir, String relativePath) {
        Path normalizedBase = baseDir.toAbsolutePath().normalize();
        Path resolved = normalizedBase.resolve(relativePath).normalize();
        if (!resolved.startsWith(normalizedBase)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Caminho de arquivo inválido");
        }
        return resolved;
    }

    private String sanitizeFilename(String raw) {
        String cleaned = (raw != null ? raw : "arquivo").replaceAll("[\\r\\n\\\\/\"<>|:*?]", "_").trim();
        if (cleaned.length() > 140) cleaned = cleaned.substring(0, 140);
        return cleaned.isEmpty() ? "arquivo" : cleaned;
    }

    @GetMapping
    public List<AnexoDto> listar(@RequestParam Long trocaId) {
        findOwnedTroca(trocaId);
        return anexoRepository.findByTrocaIdOrderByCriadoEmDesc(trocaId).stream()
                .map(this::toDto).toList();
    }

    @PostMapping
    public AnexoDto upload(@RequestParam("file") MultipartFile file,
                           @RequestParam Long trocaId,
                           @RequestParam(required = false) String descricao) throws IOException {
        Troca troca = findOwnedTroca(trocaId);

        if (file == null || file.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Arquivo vazio não permitido.");
        }
        if (file.getSize() > MAX_ATTACHMENT_BYTES) {
            throw new ResponseStatusException(HttpStatus.PAYLOAD_TOO_LARGE, "Arquivo excede o limite máximo de 10 MB.");
        }

        String safeName = sanitizeFilename(file.getOriginalFilename());
        int dotIdx = safeName.lastIndexOf('.');
        String ext = dotIdx >= 0 ? safeName.substring(dotIdx).toLowerCase() : "";
        if (!ALLOWED_EXTENSIONS.contains(ext)) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Formato de arquivo não permitido. Use: .pdf, .jpg, .jpeg, .png, .webp ou .gif."
            );
        }

        Path dir = Paths.get(uploadDir, "anexos").toAbsolutePath().normalize();
        Files.createDirectories(dir);

        String filename = "anexo-" + UUID.randomUUID() + ext;
        Path dest = resolveSafePath(dir, filename);
        Files.copy(file.getInputStream(), dest);

        Anexo anexo = new Anexo();
        anexo.setTroca(troca);
        anexo.setNomeArquivo(safeName);
        anexo.setCaminho("anexos/" + filename);
        anexo.setDescricao(descricao);
        anexoRepository.save(anexo);

        return toDto(anexo);
    }

    @GetMapping("/{id}/download")
    public ResponseEntity<Resource> download(@PathVariable Long id) {
        Anexo anexo = findOwnedAnexo(id);
        Path path = resolveSafePath(Paths.get(uploadDir), anexo.getCaminho());
        if (!Files.exists(path)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Arquivo físico não encontrado");
        }
        Resource resource = new FileSystemResource(path);

        String safeName = sanitizeFilename(anexo.getNomeArquivo());
        int dotIdx = safeName.lastIndexOf('.');
        String ext = dotIdx >= 0 ? safeName.substring(dotIdx).toLowerCase() : "";
        String contentType = EXT_TO_MIME.getOrDefault(ext, MediaType.APPLICATION_OCTET_STREAM_VALUE);

        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "inline; filename=\"" + safeName + "\"")
                .header(HttpHeaders.CONTENT_TYPE, contentType)
                .header("X-Content-Type-Options", "nosniff")
                .header(HttpHeaders.CACHE_CONTROL, "private, max-age=300")
                .body(resource);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deletar(@PathVariable Long id) throws IOException {
        Anexo anexo = findOwnedAnexo(id);
        try {
            Path path = resolveSafePath(Paths.get(uploadDir), anexo.getCaminho());
            Files.deleteIfExists(path);
        } catch (Exception ignored) {}
        anexoRepository.delete(anexo);
        return ResponseEntity.noContent().build();
    }
}
