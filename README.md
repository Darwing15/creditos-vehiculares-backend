# Sistema de Créditos Vehiculares

Backend Java 21 y Spring Boot 3.5 con PostgreSQL, Flyway, JPA y seguridad JWT.

## Documentación

- [Clientes paginados](docs/customers/clientes-listado-paginado.md) y [consulta DNI con Factiliza](docs/customers/factiliza-dni.md)
- [Inventario paginado](docs/vehicles/inventario-listado-paginado.md)
- [Solicitudes paginadas](docs/credit/solicitudes-listado-paginado.md), [responsable de resolución](docs/credit/responsable-resolucion.md), [formalización](docs/credit/formalizacion-propuesta.md) y [fechas e impresión](docs/credit/fechas-e-impresion.md)
- [Cobranza de cuotas](docs/payments/cobranza.md) y [Caja](src/main/java/pe/sotomayor/creditos/cash/README.md)
- [Dashboard](docs/reports/dashboard.md) y [reportes operativos](docs/reports/operativos.md)
- [Configuración del sistema](docs/settings/configuracion.md) y [usuarios paginados](docs/security/usuarios-listado-paginado.md)
- [Estándar de pruebas](docs/testing-standard.md)

La Guía de Arquitectura, el Domain Model, los ADR y las Reglas de Negocio se mantienen en los documentos de proyecto de `Group_S`. Los anexos del repositorio describen los contratos implementados, su configuración y operación.

## Configuración local

La conexión a PostgreSQL, la clave JWT y las credenciales externas se configuran fuera del código. Si el entorno usa `creditos-local.properties`, inclúyelo explícitamente en la configuración de arranque.

Para Factiliza, configura `app.identity-lookup.token` sin el prefijo `Bearer` y `app.identity-lookup.enabled=true`. Conserva el token en la configuración privada del backend y reinicia al cambiarlo.

El límite mensual predeterminado de 100 es el presupuesto local. Ajústalo si la cuenta externa también recibe consumos desde otros sistemas o el panel.

### Recuperación de contraseña

El enlace «¿Olvidaste tu contraseña?» envía un correo al usuario habilitado. El enlace dura 15 minutos, se usa una vez y solo puede solicitarse un nuevo envío cada 2 minutos por cuenta. Al guardar la nueva contraseña se revocan las sesiones anteriores. El envío se procesa en segundo plano.

Configura el envío en el backend mediante variables de entorno o las propiedades del archivo externo que carga el proceso.

| Variable de entorno | Clave en `creditos-local.properties` | Valor |
| --- | --- | --- |
| `PASSWORD_RESET_FRONTEND_ORIGIN` | `app.security.password-reset.frontend-origin` | Un solo origen HTTPS del frontend accesible para quien recibe el enlace. En desarrollo también se admite `http://localhost:5173`. |
| `PASSWORD_RESET_FROM` | `app.security.password-reset.from` | Remitente autorizado por el proveedor. |
| `SPRING_MAIL_HOST` | `spring.mail.host` | Host SMTP, por ejemplo `smtp.gmail.com` para Gmail. |
| `SPRING_MAIL_PORT` | `spring.mail.port` | Puerto SMTP, normalmente `587` para STARTTLS. |
| `SPRING_MAIL_USERNAME` | `spring.mail.username` | Usuario SMTP. En Gmail, la dirección completa de la cuenta remitente. |
| `SPRING_MAIL_PASSWORD` | `spring.mail.password` | Credencial SMTP de la cuenta remitente. |

La conexión SMTP requiere autenticación y STARTTLS por defecto. El frontend debe servir la aplicación también en la ruta directa `/restablecer-contrasena`. En una base nueva, Flyway crea los campos de recuperación como parte de V2.

El HTTP 202 confirma que el backend aceptó la solicitud. El envío ocurre después. Si el log indica `MailAuthenticationException`, revisa la cuenta y la credencial en la configuración que carga esa instancia. El log incluye el código SMTP cuando está disponible.

Con Gmail, activa la verificación en dos pasos y genera una [contraseña de aplicación](https://support.google.com/accounts/answer/185833?hl=es) para la cuenta remitente, si está disponible. Guarda los 16 caracteres sin espacios en `spring.mail.password`. Google revoca estas credenciales cuando cambia la contraseña de la cuenta. Reinicia el backend tras actualizar el archivo y espera dos minutos desde la última emisión antes de solicitar otro enlace, incluso si falló la autenticación SMTP.

## Migraciones

Flyway administra el esquema y Hibernate usa `ddl-auto=validate`. V8 crea Cobranza, V9 consolida Caja, V10 crea la configuración global y V11 agrega la caché y los contadores de consulta de DNI. Revisa el historial Flyway del origen antes de actualizar una base con migraciones anteriores de distinto checksum o con versiones que ya no existen en el árbol actual. [Inicialización y despliegue](docs/inicializacion-y-despliegue.md)

## Inicialización y despliegue

Consultar [Inicialización y despliegue](docs/inicializacion-y-despliegue.md) para crear el primer administrador mediante consola o preparar una base nueva para restauración, sin contraseñas predefinidas. Los datos de prueba bajo `src/test` no se empaquetan en el JAR. Las bases anteriores requieren el procedimiento de transición documentado; no usar `flyway repair` como sustituto.

## Pruebas

```text
mvn test
```

Las pruebas de persistencia utilizan PostgreSQL aislado en Testcontainers y requieren Docker. Las consultas externas se simulan y no necesitan token real. Para regenerar MapStruct y validar solo el caso de uso de consulta:

```text
mvn -Dtest=LookupCustomerIdentityServiceTest clean test
```

Registra el conteo de pruebas en la evidencia fechada de cada entrega. La prueba de consulta inicializa el mapper con `Mappers.getMapper(IdentityLookupMapper.class)`.
