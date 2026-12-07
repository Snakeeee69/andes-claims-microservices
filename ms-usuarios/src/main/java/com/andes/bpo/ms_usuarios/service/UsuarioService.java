package com.andes.bpo.ms_usuarios.service;

import com.andes.bpo.ms_usuarios.dto.ActualizarUsuarioRequest;
import com.andes.bpo.ms_usuarios.dto.RegistroCredencialRemoto;
import com.andes.bpo.ms_usuarios.dto.RegistroUsuarioRequest;
import com.andes.bpo.ms_usuarios.exception.RecursoNoEncontradoException;
import com.andes.bpo.ms_usuarios.exception.ReglaNegocioException;
import com.andes.bpo.ms_usuarios.model.Usuario;
import com.andes.bpo.ms_usuarios.repository.UsuarioRepository;
import jakarta.mail.internet.MimeMessage;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;

import java.security.SecureRandom;
import java.time.LocalDate;
import java.util.List;
import java.util.Locale;

@Service
@RequiredArgsConstructor
public class UsuarioService {

    private final UsuarioRepository usuarioRepository;
    private final JavaMailSender mailSender;

    @Value("${servicios.auth-uri}")
    private String authUri;

    @Value("${spring.mail.username}")
    private String correoRemitente;

    private final RestClient restClient = RestClient.create();
    private final SecureRandom secureRandom = new SecureRandom();
    private static final String CARACTERES_CLAVE = "ABCDEFGHJKLMNPQRSTUVWXYZabcdefghijkmnpqrstuvwxyz23456789";

    public String normalizarRut(String rut) {
        return rut == null ? "" : rut.replaceAll("[^0-9kK]", "").toUpperCase(Locale.ROOT);
    }

    private String generarClaveProvisoria() {
        StringBuilder sb = new StringBuilder(8);
        for (int i = 0; i < 8; i++) {
            sb.append(CARACTERES_CLAVE.charAt(secureRandom.nextInt(CARACTERES_CLAVE.length())));
        }
        return sb.toString();
    }

    private String generarCodigoVerificacion() {
        return String.format("%06d", secureRandom.nextInt(1_000_000));
    }

    public Usuario registrarUsuario(RegistroUsuarioRequest req) {
        String rutLimpio = normalizarRut(req.rut());
        String correoLimpio = req.correo().trim().toLowerCase(Locale.ROOT);

        if (usuarioRepository.existsByRut(rutLimpio)) {
            throw new ReglaNegocioException("Este RUT ya está registrado");
        }
        if (usuarioRepository.existsByCorreoIgnoreCase(correoLimpio)) {
            throw new ReglaNegocioException("Este correo ya está registrado");
        }
        if (req.fechaNacimiento() != null && req.fechaNacimiento().isAfter(LocalDate.now())) {
            throw new ReglaNegocioException("La fecha de nacimiento no puede ser futura");
        }

        Usuario nuevo = Usuario.builder()
                .rut(rutLimpio)
                .nombre(req.nombre().trim())
                .apellido(req.apellido().trim())
                .fechaNacimiento(req.fechaNacimiento())
                .correo(correoLimpio)
                .telefono(req.telefono() != null ? req.telefono().trim() : null)
                .direccion(req.direccion() != null ? req.direccion().trim() : null)
                .aseguradora(req.aseguradora() != null ? req.aseguradora().trim() : null)
                .rol(req.rol() != null && !req.rol().isBlank() ? req.rol() : "ASEGURADO_NATURAL")
                .equipo(req.equipo())
                .tipoLiquidador(req.tipoLiquidador())
                .idArea(req.idArea())
                .build();

        Usuario guardado = usuarioRepository.save(nuevo);

        String claveProvisoria = (req.passwordHash() != null && !req.passwordHash().isBlank())
                ? req.passwordHash().trim()
                : generarClaveProvisoria();
        String codigoVerificacion = generarCodigoVerificacion();

        try {
            restClient.post()
                    .uri(authUri + "/api/auth/interno/credenciales")
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(new RegistroCredencialRemoto(
                            guardado.getIdUsuario(),
                            rutLimpio,
                            claveProvisoria,
                            codigoVerificacion,
                            true
                    ))
                    .retrieve()
                    .toBodilessEntity();
        } catch (Exception e) {
            usuarioRepository.delete(guardado);
            throw new ReglaNegocioException("No se pudo sincronizar la credencial en el servicio de autenticación");
        }

        enviarCorreoCredencialesIniciales(
                guardado.getCorreo(),
                guardado.getNombre(),
                guardado.getRut(),
                claveProvisoria,
                codigoVerificacion
        );

        return guardado;
    }

    private void enviarCorreoCredencialesIniciales(
            String destinatario,
            String nombre,
            String rut,
            String claveProvisoria,
            String codigoVerificacion
    ) {
        try {
            MimeMessage mensaje = mailSender.createMimeMessage();
            MimeMessageHelper helper = new MimeMessageHelper(mensaje, true, "UTF-8");
            helper.setFrom(correoRemitente, "Andes BPO - Accesos");
            helper.setTo(destinatario);
            helper.setSubject("Credenciales de acceso - Andes BPO");

            String html = """
                    <div style="font-family: Arial, sans-serif; max-width: 540px; margin: 0 auto; padding: 24px; border: 1px solid #e2e8f0; border-radius: 12px;">
                      <h2 style="color: #1B4332; margin-bottom: 8px;">¡Bienvenido a Andes BPO!</h2>
                      <p style="color: #334155; font-size: 15px;">Hola <strong>%s</strong>,</p>
                      <p style="color: #334155; font-size: 15px;">El administrador ha creado tu cuenta en la plataforma <strong>Andes BPO</strong>. Utiliza los siguientes datos para tu primer inicio de sesión:</p>
                      <div style="background-color: #f1f5f9; border-radius: 8px; padding: 16px; margin: 18px 0;">
                        <p style="margin: 0 0 8px 0; color: #0f172a; font-size: 14px;"><strong>RUT de acceso:</strong> %s</p>
                        <p style="margin: 0 0 8px 0; color: #0f172a; font-size: 14px;"><strong>Contraseña provisoria:</strong> <span style="font-family: monospace; font-size: 16px; font-weight: bold; color: #1B4332;">%s</span></p>
                        <p style="margin: 0; color: #0f172a; font-size: 14px;"><strong>Código de verificación (primer ingreso):</strong> <span style="font-family: monospace; font-size: 16px; font-weight: bold; color: #1d4ed8;">%s</span></p>
                      </div>
                      <p style="color: #64748b; font-size: 13px;">Por seguridad, al ingresar por primera vez deberás ingresar el código de verificación y definir tu contraseña personal definitiva.</p>
                    </div>
                    """.formatted(nombre, rut, claveProvisoria, codigoVerificacion);

            helper.setText(html, true);
            mailSender.send(mensaje);
        } catch (Exception e) {
            System.err.println("No se pudo enviar correo de credenciales iniciales: " + e.getMessage());
        }
    }

    public Usuario obtenerPorRut(String rut) {
        return usuarioRepository.findByRut(normalizarRut(rut))
                .orElseThrow(() -> new RecursoNoEncontradoException("Usuario no encontrado para el RUT indicado"));
    }

    public Usuario obtenerPorId(Integer id) {
        return usuarioRepository.findById(id)
                .orElseThrow(() -> new RecursoNoEncontradoException("Usuario no encontrado"));
    }

    public Usuario actualizarUsuario(Integer id, ActualizarUsuarioRequest datos) {
        Usuario usuario = obtenerPorId(id);
        String correoLimpio = datos.correo().trim().toLowerCase(Locale.ROOT);

        if (usuarioRepository.existsByCorreoIgnoreCaseAndIdUsuarioNot(correoLimpio, id)) {
            throw new ReglaNegocioException("El correo ya pertenece a otro usuario");
        }

        usuario.setNombre(datos.nombre().trim());
        usuario.setApellido(datos.apellido().trim());
        if (datos.fechaNacimiento() != null) usuario.setFechaNacimiento(datos.fechaNacimiento());
        usuario.setCorreo(correoLimpio);
        if (datos.telefono() != null) usuario.setTelefono(datos.telefono().trim());
        if (datos.direccion() != null) usuario.setDireccion(datos.direccion().trim());
        if (datos.aseguradora() != null) usuario.setAseguradora(datos.aseguradora().trim());
        if (datos.rol() != null && !datos.rol().isBlank()) usuario.setRol(datos.rol());
        if (datos.equipo() != null) usuario.setEquipo(datos.equipo());
        if (datos.tipoLiquidador() != null) usuario.setTipoLiquidador(datos.tipoLiquidador());
        if (datos.idArea() != null) usuario.setIdArea(datos.idArea());

        return usuarioRepository.save(usuario);
    }

    public void eliminarUsuario(Integer id) {
        Usuario usuario = obtenerPorId(id);
        try {
            restClient.delete()
                    .uri(authUri + "/api/auth/interno/credenciales/" + id)
                    .retrieve()
                    .toBodilessEntity();
        } catch (Exception e) {
            System.err.println("Advertencia al eliminar credencial remota: " + e.getMessage());
        }
        usuarioRepository.delete(usuario);
    }

    public List<Usuario> listarTodos() {
        return usuarioRepository.findAll();
    }

    public List<Usuario> listarLiquidadoresPorEquipo(String equipo) {
        return usuarioRepository.findByEquipoAndRolStartingWith(equipo.toUpperCase(Locale.ROOT), "LIQUIDADOR");
    }

    public Usuario actualizarFotoPerfil(Integer id, String urlFoto) {
        Usuario usuario = obtenerPorId(id);
        usuario.setFotoPerfilUrl(urlFoto);
        return usuarioRepository.save(usuario);
    }
}