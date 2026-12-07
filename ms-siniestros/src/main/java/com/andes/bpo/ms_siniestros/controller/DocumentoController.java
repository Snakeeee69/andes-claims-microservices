package com.andes.bpo.ms_siniestros.controller;

import com.andes.bpo.ms_siniestros.model.DocumentoSiniestro;
import com.andes.bpo.ms_siniestros.service.SiniestroService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.Resource;
import org.springframework.core.io.UrlResource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.util.List;
import java.util.UUID;

@RestController
@Tag(name = "4. Documentos y Evidencias", description = "Carga y consulta de respaldos digitales (PDF, fotos, presupuestos) asociados a un siniestro")
public class DocumentoController {

    private final SiniestroService siniestroService;

    @Value("${app.upload.dir:uploads/siniestros}")
    private String uploadDir;

    public DocumentoController(SiniestroService siniestroService) {
        this.siniestroService = siniestroService;
    }

    @Operation(summary = "Subir documento al siniestro (JSON)", description = "Adjunta un documento o evidencia al siniestro y dispara una notificación automática indicando el tipo de archivo (ej. PDF).")
    @PostMapping({"/api/documentos/siniestro/{siniestroId}", "/api/siniestros/{siniestroId}/documentos"})
    public ResponseEntity<DocumentoSiniestro> subir(
            @Parameter(description = "ID del siniestro", example = "1") @PathVariable Long siniestroId,
            @RequestBody DocumentoSiniestro doc) {
        return ResponseEntity.ok(siniestroService.agregarDocumento(siniestroId, doc));
    }

    @Operation(summary = "Subir foto o archivo físico al siniestro", description = "Recibe una foto o archivo (multipart/form-data), lo guarda en el servidor y registra el documento en el siniestro.")
    @PostMapping(
        value = {"/api/documentos/siniestro/{siniestroId}/archivo", "/api/siniestros/{siniestroId}/documentos/archivo"},
        consumes = MediaType.MULTIPART_FORM_DATA_VALUE
    )
    public ResponseEntity<DocumentoSiniestro> subirArchivo(
            @Parameter(description = "ID del siniestro", example = "1") @PathVariable Long siniestroId,
            @RequestParam("file") MultipartFile file) throws IOException {

        if (file.isEmpty()) {
            throw new IllegalArgumentException("El archivo está vacío.");
        }

        Path carpeta = Paths.get(uploadDir).toAbsolutePath().normalize();
        Files.createDirectories(carpeta);

        String nombreOriginal = file.getOriginalFilename() != null ? file.getOriginalFilename() : "foto.jpg";
        String nombreGuardado = UUID.randomUUID() + "_" + nombreOriginal.replaceAll("\\s+", "_");
        Path destino = carpeta.resolve(nombreGuardado);

        Files.copy(file.getInputStream(), destino, StandardCopyOption.REPLACE_EXISTING);

        DocumentoSiniestro doc = new DocumentoSiniestro();
        doc.setNombreArchivo(nombreOriginal);
        doc.setTipoDocumento(file.getContentType() != null ? file.getContentType() : "image/jpeg");
        doc.setUrlArchivo("/api/documentos/archivo/" + nombreGuardado);

        return ResponseEntity.ok(siniestroService.agregarDocumento(siniestroId, doc));
    }

    @Operation(summary = "Ver o descargar archivo guardado", description = "Devuelve la imagen o archivo físico guardado en el servidor.")
    @GetMapping("/api/documentos/archivo/{nombreArchivo}")
    public ResponseEntity<Resource> verArchivo(@PathVariable String nombreArchivo) throws IOException {
        Path archivo = Paths.get(uploadDir).toAbsolutePath().normalize().resolve(nombreArchivo).normalize();
        Resource recurso = new UrlResource(archivo.toUri());

        if (!recurso.exists()) {
            throw new IllegalArgumentException("Archivo no encontrado: " + nombreArchivo);
        }

        String contentType = Files.probeContentType(archivo);
        if (contentType == null) {
            contentType = MediaType.APPLICATION_OCTET_STREAM_VALUE;
        }

        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(contentType))
                .header(HttpHeaders.CONTENT_DISPOSITION, "inline; filename=\"" + recurso.getFilename() + "\"")
                .body(recurso);
    }

    @Operation(summary = "Listar documentos del siniestro", description = "Devuelve todos los documentos y respaldos digitales cargados para un siniestro.")
    @GetMapping({"/api/documentos/siniestro/{siniestroId}", "/api/siniestros/{siniestroId}/documentos"})
    public ResponseEntity<List<DocumentoSiniestro>> listar(
            @Parameter(description = "ID del siniestro", example = "1") @PathVariable Long siniestroId) {
        return ResponseEntity.ok(siniestroService.listarDocumentos(siniestroId));
    }
}