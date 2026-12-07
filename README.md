# Andes BPO — Backend Microservicios

Arquitectura de microservicios para la plataforma **Andes BPO (Seguimiento de Siniestros)**. Provee los servicios de autenticación con JWT, gestión de usuarios (asegurados y personal interno), notificaciones por correo electrónico y ciclo de vida completo de siniestros, documentos e historial de eventos.

---

## Arquitectura y Servicios

El tráfico de la aplicación móvil Android se centraliza a través de un **API Gateway** expuesto en el puerto `8080` (accesible como `http://10.0.2.2:8080/` desde el emulador Android):

* **API Gateway (`:8080`)**: Enrutamiento unificado hacia los microservicios y validación de cabeceras.
* **Microservicio de Usuarios y Autenticación**: Registro, inicio de sesión, emisión de tokens JWT, actualización de perfil, cambio obligatorio de clave y recuperación de contraseña mediante códigos de 6 dígitos enviados por correo.
* **Microservicio de Siniestros**: Creación de denuncios, consulta por asegurado o global, carga de documentos adjuntos y trazabilidad de historial.

---

## Tecnologías

* **Lenguaje:** Java 17+
* **Framework:** Spring Boot 3.x (Spring Web, Spring Security, Spring Data JPA)
* **Seguridad:** JSON Web Tokens (JWT) + encriptación de contraseñas
* **Notificaciones:** Spring Boot Mail (`JavaMailSender` / SMTP)
* **Base de Datos:** Relacional (PostgreSQL / MySQL)
* **Gestor de Dependencias:** Maven / Gradle

---

## Configuración e Instalación

### 1. Variables de entorno / `application.properties`

Configura las credenciales de base de datos, firma JWT y servidor SMTP en cada microservicio:

```properties
# Base de datos
spring.datasource.url=jdbc:postgresql://localhost:5432/andes_bpo
spring.datasource.username=TU_USUARIO_BD
spring.datasource.password=TU_PASSWORD_BD
spring.jpa.hibernate.ddl-auto=update

# Seguridad JWT
jwt.secret=TU_CLAVE_SECRETA_JWT_256_BITS
jwt.expiration=86400000

# Servicio de Correo (SMTP)
spring.mail.host=smtp.gmail.com
spring.mail.port=587
spring.mail.username=tu_correo@gmail.com
spring.mail.password=TU_CONTRASEÑA_DE_APLICACION
spring.mail.properties.mail.smtp.auth=true
spring.mail.properties.mail.smtp.starttls.enable=true
