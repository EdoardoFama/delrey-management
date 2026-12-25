package com.delrey.api;

import com.delrey.carro.Carro;
import com.delrey.carro.CarroRepository;
import com.delrey.config.UserContextService;
import org.springframework.beans.factory.annotation.Value;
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
import java.util.Map;
import java.util.Set;
import java.util.UUID;

@RestController
@RequestMapping("/api/carro")
public class CarroApiController {

    private static final long MAX_PHOTO_BYTES = 5L * 1024 * 1024; // 5 MB
    private static final Set<String> ALLOWED_PHOTO_EXTENSIONS = Set.of(
            ".jpg", ".jpeg", ".png", ".webp", ".gif"
    );
    private static final Map<String, MediaType> PHOTO_MIME = Map.of(
            ".jpg", MediaType.IMAGE_JPEG,
            ".jpeg", MediaType.IMAGE_JPEG,
            ".png", MediaType.IMAGE_PNG,
            ".webp", MediaType.parseMediaType("image/webp"),
            ".gif", MediaType.IMAGE_GIF
    );

    private final CarroRepository carroRepository;
    private final UserContextService userContextService;

    @Value("${app.upload-dir}")
    private String uploadDir;

    public CarroApiController(CarroRepository carroRepository, UserContextService userContextService) {
        this.carroRepository = carroRepository;
        this.userContextService = userContextService;
    }

    record CarroDto(Long id, String modelo, Integer ano, String motor, String versao,
                    String placa, Integer kmAtual, String cor, String fotoUrl, String observacoes, String tipoVeiculo) {}

    record CarroUpdateRequest(String modelo, Integer ano, String motor, String versao,
                               String placa, Integer kmAtual, String cor, String observacoes, String tipoVeiculo) {}

    private CarroDto toDto(Carro c) {
        String fotoUrl = c.getFotoPath() != null ? "/api/carro/foto" : null;
        return new CarroDto(c.getId(), c.getModelo(), c.getAno(), c.getMotor(), c.getVersao(),
                c.getPlaca(), c.getKmAtual(), c.getCor(), fotoUrl, c.getObservacoes(),
                c.getTipoVeiculo() != null ? c.getTipoVeiculo() : "CARRO");
    }

    @GetMapping
    public CarroDto get() {
        return toDto(userContextService.getCarroDoUsuarioAtual());
    }

    @GetMapping("/list")
    public java.util.List<CarroDto> listAll() {
        String username = userContextService.getCurrentUsername();
        return carroRepository.findAllByUsuarioOrderByIdAsc(username).stream()
                .map(this::toDto)
                .toList();
    }

    @PostMapping("/new")
    public CarroDto createNew(@RequestBody CarroUpdateRequest req) {
        String username = userContextService.getCurrentUsername();
        Carro carro = new Carro();
        carro.setUsuario(username);
        carro.setModelo(req.modelo() != null ? req.modelo() : "Novo Veículo");
        carro.setAno(req.ano() != null ? req.ano() : 2026);
        carro.setMotor(req.motor() != null ? req.motor() : "");
        carro.setVersao(req.versao() != null ? req.versao() : "");
        carro.setPlaca(req.placa() != null ? req.placa() : "");
        carro.setKmAtual(req.kmAtual() != null ? req.kmAtual() : 0);
        carro.setCor(req.cor() != null ? req.cor() : "");
        carro.setObservacoes(req.observacoes() != null ? req.observacoes() : "");
        String tipo = req.tipoVeiculo() != null && !req.tipoVeiculo().isBlank()
                ? req.tipoVeiculo().toUpperCase()
                : (req.modelo() != null && req.modelo().toLowerCase().contains("moto") ? "MOTO" : "CARRO");
        carro.setTipoVeiculo(tipo);
        return toDto(carroRepository.save(carro));
    }

    @PutMapping
    public CarroDto update(@RequestBody CarroUpdateRequest req) {
        Carro carro = userContextService.getCarroDoUsuarioAtual();
        if (req.modelo() != null) carro.setModelo(req.modelo());
        if (req.ano() != null) carro.setAno(req.ano());
        if (req.motor() != null) carro.setMotor(req.motor());
        if (req.versao() != null) carro.setVersao(req.versao());
        if (req.placa() != null) carro.setPlaca(req.placa());
        if (req.kmAtual() != null) carro.setKmAtual(req.kmAtual());
        if (req.cor() != null) carro.setCor(req.cor());
        if (req.observacoes() != null) carro.setObservacoes(req.observacoes());
        if (req.tipoVeiculo() != null && !req.tipoVeiculo().isBlank()) carro.setTipoVeiculo(req.tipoVeiculo().toUpperCase());
        return toDto(carroRepository.save(carro));
    }

    @PostMapping("/foto")
    public CarroDto uploadFoto(@RequestParam("file") MultipartFile file) throws IOException {
        Carro carro = userContextService.getCarroDoUsuarioAtual();

        if (file == null || file.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Arquivo vazio não permitido.");
        }
        if (file.getSize() > MAX_PHOTO_BYTES) {
            throw new ResponseStatusException(HttpStatus.PAYLOAD_TOO_LARGE, "A foto excede o limite máximo de 5 MB.");
        }

        String orig = file.getOriginalFilename() != null ? file.getOriginalFilename() : "";
        int dotIdx = orig.lastIndexOf('.');
        String ext = dotIdx >= 0 ? orig.substring(dotIdx).toLowerCase() : "";
        if (!ALLOWED_PHOTO_EXTENSIONS.contains(ext)) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Formato de imagem não permitido. Use: .jpg, .jpeg, .png, .webp ou .gif."
            );
        }

        Path dir = Paths.get(uploadDir).toAbsolutePath().normalize();
        Files.createDirectories(dir);

        String filename = "carro-" + UUID.randomUUID() + ext;
        Path dest = dir.resolve(filename).normalize();
        if (!dest.startsWith(dir)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Caminho de arquivo inválido.");
        }

        if (carro.getFotoPath() != null) {
            try {
                Path oldPath = dir.resolve(carro.getFotoPath()).normalize();
                if (oldPath.startsWith(dir)) {
                    Files.deleteIfExists(oldPath);
                }
            } catch (Exception ignored) {}
        }

        Files.copy(file.getInputStream(), dest);
        carro.setFotoPath(filename);
        return toDto(carroRepository.save(carro));
    }

    @GetMapping("/foto")
    public ResponseEntity<byte[]> getFoto() throws IOException {
        Carro carro = userContextService.getCarroDoUsuarioAtual();
        if (carro.getFotoPath() == null) return ResponseEntity.notFound().build();

        Path dir = Paths.get(uploadDir).toAbsolutePath().normalize();
        Path path = dir.resolve(carro.getFotoPath()).normalize();
        if (!path.startsWith(dir) || !Files.exists(path)) return ResponseEntity.notFound().build();

        byte[] bytes = Files.readAllBytes(path);
        String name = path.getFileName().toString().toLowerCase();
        int dotIdx = name.lastIndexOf('.');
        String ext = dotIdx >= 0 ? name.substring(dotIdx) : "";
        MediaType mediaType = PHOTO_MIME.getOrDefault(ext, MediaType.IMAGE_JPEG);

        return ResponseEntity.ok()
                .contentType(mediaType)
                .header("X-Content-Type-Options", "nosniff")
                .header(HttpHeaders.CACHE_CONTROL, "private, max-age=300")
                .body(bytes);
    }
}
