# Responsable de la resolución de una solicitud

La revisión muestra el nombre de quien resolvió la solicitud cuando está disponible. La fuente es el `resolvedBy` ya registrado: no se sustituye por el nombre de la persona que consulta.

`GET /api/credit-applications/{applicationCode}/resolver` requiere `credit-applications:read`. Primero comprueba que la solicitud exista y pertenezca a la sucursal autenticada; después consulta solo el nombre del usuario referido. Devuelve `{ "resolvedBy": 42, "name": "ANA PEREZ" }`. Una solicitud sin responsable devuelve ambos campos nulos; un usuario eliminado o ausente conserva el identificador y devuelve nombre nulo. La consulta incluye usuarios inactivos. Una solicitud ajena o inexistente devuelve 404; sin autenticación o lectura, 401 o 403.

El permiso de lectura de solicitudes permite ver el nombre del responsable asociado a cada solicitud accesible, incluso si el usuario actualmente pertenece a otra sucursal; no requiere el permiso administrativo `security:users:read` y no expone correo, rol, claves ni un directorio de usuarios. Esta es una ampliación explícita de los datos visibles con ese permiso. Si el negocio requiere otra política, debe modificarse antes de integrarla.

El nombre es el nombre **actual** del registro de usuario, no una fotografía histórica: si se edita, también cambiará en las consultas posteriores. El identificador almacenado no se altera. Si el nombre no está disponible, falla la consulta auxiliar, llega tarde o corresponde a otro identificador, el frontend conserva `usuario #…`. Si no hay responsable, no se inventa uno.

La consulta es solo de lectura y no necesita migraciones. Las pruebas del servicio, de seguridad HTTP, de persistencia en PostgreSQL y de navegador cubren nombres, sucursales, permisos, usuarios inactivos o eliminados, errores y respuestas tardías. El navegador utiliza una API simulada.
