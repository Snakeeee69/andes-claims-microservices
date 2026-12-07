package com.andes.bpo.ms_usuarios.controller;

import com.andes.bpo.ms_usuarios.dto.ActualizarUsuarioRequest;
import com.andes.bpo.ms_usuarios.dto.RegistroUsuarioRequest;
import com.andes.bpo.ms_usuarios.model.Usuario;
import com.andes.bpo.ms_usuarios.service.UsuarioService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.Resource;
import org.springframework.core.io.UrlResource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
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
@RequestMapping("/api/usuarios")
@RequiredArgsConstructor
@Tag(name = "Gestión de Usuarios", description = "Registro, consulta y actualización de perfiles de asegurados, analistas y liquidadores")
public class UsuarioController {

    private final UsuarioService usuarioService;

    @Value("${app.upload.dir:uploads/perfiles}")
    private String uploadDir;

    @Operation(summary = "Crear usuario desde Administración")
    @PostMapping({"/registro", "/admin"})
    public ResponseEntity<Usuario> registrarUsuario(
            @RequestHeader(value = "X-Auth-Rol", required = false) String rolSolicitante,
            @Valid @RequestBody RegistroUsuarioRequest req) {
        if (rolSolicitante != null && !rolSolicitante.isBlank() && !"ADMINISTRADOR".equalsIgnoreCase(rolSolicitante)) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).build();
        }
        return ResponseEntity.status(HttpStatus.CREATED).body(usuarioService.registrarUsuario(req));
    }

    public ResponseEntity<Usuario> registrarUsuario(RegistroUsuarioRequest req) {
        return registrarUsuario(null, req);
    }

    @Operation(summary = "Buscar usuario por RUT")
    @GetMapping("/rut/{rut}")
    public ResponseEntity<Usuario> obtenerPorRut(
            @Parameter(description = "RUT del usuario", example = "158423715")
            @PathVariable String rut) {
        return ResponseEntity.ok(usuarioService.obtenerPorRut(rut));
    }

    @Operation(summary = "Buscar usuario por ID")
    @GetMapping("/{id}")
    public ResponseEntity<Usuario> obtenerPorId(
            @Parameter(description = "ID interno del usuario", example = "1")
            @PathVariable Integer id) {
        return ResponseEntity.ok(usuarioService.obtenerPorId(id));
    }

    @Operation(summary = "Actualizar perfil de usuario")
    @PutMapping("/{id}")
    public ResponseEntity<Usuario> actualizarUsuario(
            @Parameter(description = "ID interno del usuario a editar", example = "1")
            @PathVariable Integer id,
            @Valid @RequestBody ActualizarUsuarioRequest datos) {
        return ResponseEntity.ok(usuarioService.actualizarUsuario(id, datos));
    }

    @Operation(summary = "Eliminar usuario (Administrador)")
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> eliminarUsuario(@PathVariable Integer id) {
        usuarioService.eliminarUsuario(id);
        return ResponseEntity.noContent().build();
    }

    @Operation(summary = "Subir foto de perfil")
    @PostMapping(value = "/{id}/foto-perfil", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<Usuario> subirFotoPerfil(
            @Parameter(description = "ID interno del usuario", example = "1")
            @PathVariable Integer id,
            @RequestParam("file") MultipartFile file) throws IOException {

        if (file.isEmpty()) {
            throw new IllegalArgumentException("El archivo está vacío.");
        }

        Path carpeta = Paths.get(uploadDir).toAbsolutePath().normalize();
        Files.createDirectories(carpeta);

        String nombreOriginal = file.getOriginalFilename() != null ? file.getOriginalFilename() : "perfil.jpg";
        String nombreGuardado = "perfil_" + id + "_" + UUID.randomUUID() + "_" + nombreOriginal.replaceAll("\\s+", "_");
        Path destino = carpeta.resolve(nombreGuardado);

        Files.copy(file.getInputStream(), destino, StandardCopyOption.REPLACE_EXISTING);

        String urlPublica = "/api/usuarios/foto-perfil/" + nombreGuardado;
        return ResponseEntity.ok(usuarioService.actualizarFotoPerfil(id, urlPublica));
    }

    @Operation(summary = "Ver foto de perfil")
    @GetMapping("/foto-perfil/{nombreArchivo}")
    public ResponseEntity<Resource> verFotoPerfil(
            @Parameter(description = "Nombre del archivo guardado")
            @PathVariable String nombreArchivo) throws IOException {

        Path archivo = Paths.get(uploadDir).toAbsolutePath().normalize().resolve(nombreArchivo).normalize();
        Resource recurso = new UrlResource(archivo.toUri());

        if (!recurso.exists()) {
            throw new IllegalArgumentException("Foto de perfil no encontrada: " + nombreArchivo);
        }

        String contentType = Files.probeContentType(archivo);
        if (contentType == null) {
            contentType = MediaType.IMAGE_JPEG_VALUE;
        }

        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(contentType))
                .header(HttpHeaders.CONTENT_DISPOSITION, "inline; filename=\"" + recurso.getFilename() + "\"")
                .body(recurso);
    }

    @Operation(summary = "Listar todos los usuarios")
    @GetMapping
    public ResponseEntity<List<Usuario>> listarUsuarios() {
        return ResponseEntity.ok(usuarioService.listarTodos());
    }

    @Operation(summary = "Listar liquidadores por equipo")
    @GetMapping("/liquidadores/{equipo}")
    public ResponseEntity<List<Usuario>> listarLiquidadoresPorEquipo(
            @Parameter(description = "Nombre del equipo o ramo", example = "VEHICULOS")
            @PathVariable String equipo) {
        return ResponseEntity.ok(usuarioService.listarLiquidadoresPorEquipo(equipo));
    }
}