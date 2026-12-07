package com.andes.bpo.ms_auth_usuarios.controller;

import com.andes.bpo.ms_auth_usuarios.dto.AuthDtos.*;
import com.andes.bpo.ms_auth_usuarios.service.AuthService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
@Tag(name = "Autenticación y Seguridad", description = "Endpoints para inicio de sesión con JWT, cambio de clave obligatoria y recuperación de contraseña")
public class AuthController {

    private final AuthService authService;

    @Operation(summary = "Iniciar sesión (Login)")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Autenticación exitosa; devuelve el token JWT y los datos del usuario"),
            @ApiResponse(responseCode = "401", description = "RUT o contraseña incorrectos"),
            @ApiResponse(responseCode = "503", description = "Servicio de perfiles (ms-usuarios) no disponible")
    })
    @PostMapping("/login")
    public ResponseEntity<AuthResponse> login(@RequestBody LoginRequest request) {
        return ResponseEntity.ok(authService.login(request));
    }

    @Operation(summary = "Cambiar contraseña provisoria")
    @PostMapping("/cambiar-clave-obligatoria")
    public ResponseEntity<MensajeResponse> cambiarClaveObligatoria(@RequestBody CambioClaveObligatorioRequest req) {
        authService.cambiarClaveObligatoria(req);
        return ResponseEntity.ok(new MensajeResponse("Contraseña actualizada correctamente"));
    }

    @Operation(summary = "Solicitar código de recuperación de contraseña")
    @PostMapping("/recuperar/solicitar")
    public ResponseEntity<MensajeResponse> solicitarCodigo(@RequestBody RecuperarRequest request) {
        String msg = authService.solicitarCodigoRecuperacion(request);
        return ResponseEntity.ok(new MensajeResponse(msg));
    }

    @Operation(summary = "Confirmar nueva contraseña con código")
    @PostMapping("/recuperar/confirmar")
    public ResponseEntity<MensajeResponse> confirmarNuevaClave(@RequestBody ConfirmarClaveRequest request) {
        authService.confirmarNuevaClave(request);
        return ResponseEntity.ok(new MensajeResponse("Contraseña restablecida correctamente"));
    }

    @Operation(summary = "[Uso Interno] Crear credencial")
    @PostMapping("/interno/credenciales")
    public ResponseEntity<MensajeResponse> registrarCredencial(@RequestBody RegistroCredencialRequest req) {
        authService.registrarCredencialInterna(req);
        return ResponseEntity.status(HttpStatus.CREATED).body(new MensajeResponse("Credencial creada"));
    }

    @Operation(summary = "[Uso Interno] Eliminar credencial")
    @DeleteMapping("/interno/credenciales/{idUsuario}")
    public ResponseEntity<Void> eliminarCredencial(@PathVariable Integer idUsuario) {
        authService.eliminarCredencialInterna(idUsuario);
        return ResponseEntity.noContent().build();
    }
}