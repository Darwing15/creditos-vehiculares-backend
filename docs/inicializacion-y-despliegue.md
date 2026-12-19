# Inicialización y despliegue

Este procedimiento usa Java 21, PostgreSQL, Flyway y el JAR del backend. El servidor web no crea usuarios de demostración automáticamente. En una base nueva, la V10 crea las filas de configuración global. El primer administrador se crea mediante una herramienta de consola, de forma explícita, o se conservan los usuarios al restaurar los datos existentes.

## Atención a bases existentes

La V10 actual crea la configuración y tiene un checksum distinto de la antigua `V10__insert_default_users.sql`. Si el origen ejecutó la V10 antigua, prepara un destino nuevo y conserva el historial Flyway generado en ese destino. Si el origen ya usa la V10 actual, comprueba el conjunto de versiones y checksums para determinar si le corresponde una actualización de esquema o una restauración.

Caja quedó consolidada en V9. Flyway detectará el checksum distinto en bases que registraron la V9 vacía y las versiones faltantes en bases que registraron V12 o V13. También hay cambios en las definiciones de otras migraciones iniciales del árbol actual. Antes de restaurar datos, compara los esquemas completos y confirma si los datos de Caja y Cobranza del origen tienen las mismas columnas y restricciones de destino. Si requieren transformación, ensáyala por separado antes de continuar.

Las credenciales de demostración que estaban en las fuentes deben considerarse conocidas, incluso si se borra el archivo: podrían permanecer en el historial de Git, JAR o respaldos. Cambia las contraseñas de las cuentas afectadas o desactiva las que no deban usarse, antes de generar el respaldo a restaurar. Conserva al menos un administrador operativo con todos los permisos. No imprimas, compartas ni pongas las contraseñas en argumentos, historial de shell o archivos de ejemplo.

## Preparativos de seguridad

* Verifica la base, el servidor y el usuario de PostgreSQL con acceso para crear el esquema y aplicar las migraciones. Utiliza una base distinta por entorno y cuentas individuales de aplicación.
* Guarda los secretos reales fuera de los repositorios, con acceso restringido. La configuración actual recibe `DB_URL`, `DB_USERNAME`, `DB_PASSWORD` y `JWT_SECRET_BASE64`; configura `FRONTEND_ORIGINS` con los orígenes reales y conserva la documentación de API deshabilitada cuando corresponda. Variables de entorno no son un almacén de secretos: los procesos y administradores con permisos suficientes pueden leerlas.
* Usa TLS validado cuando las conexiones salgan del equipo, tanto hacia la API como hacia PostgreSQL; configura los parámetros TLS apropiados para tu entorno. No incluyas usuario ni contraseña en la URL JDBC.
* Las credenciales de `src/test` son exclusivamente ficticias y están fuera de las migraciones de aplicación y del JAR. No las utilices para ingresar a ninguna instalación.

## Conversión de plantillas de contrato

El backend genera el PDF de muestra al cargar una plantilla Word. En Ubuntu, instala Writer para el proceso del backend y comprueba que el usuario del servicio puede ejecutarlo. [Parámetros de LibreOffice](https://help.libreoffice.org/latest/es/text/shared/guide/start_parameters.html)

```bash
sudo apt install libreoffice-writer-nogui
sudo -u creditos /usr/bin/soffice --headless --version
```

El backend usa `soffice` del PATH del proceso por defecto. En un servicio systemd puedes fijar la ruta absoluta con un archivo de configuración adicional, creado con `sudo systemctl edit creditos-backend.service`.

```ini
[Service]
Environment="APP_CONTRACT_TEMPLATES_SOFFICE=/usr/bin/soffice"
```

Después de aplicar el parche, reconstruye y reinicia el backend con la configuración del servicio. Para desarrollo local también puedes cargar `app.contract-templates.soffice=/usr/bin/soffice` desde el archivo externo `creditos-local.properties`. Si la carga devuelve HTTP 503, consulta el log del backend. El mensaje distingue un fallo de arranque de LibreOffice, un tiempo de espera agotado, una salida con error y una conversión que termina sin generar el PDF.

## Cambiar la clave de una cuenta existente

Con el backend anterior funcionando y antes de detener escritores o hacer el respaldo, apunta `HERRAMIENTAS` al directorio `scripts/inicializacion` de la entrega «Etapa 4 - Inicializacion segura». La ubicación dentro de `Group_S` es `Etapa 4 - Inicializacion segura/backend/archivos/scripts/inicializacion`.

```bash
python3 "$HERRAMIENTAS/cambiar_clave.py"
```

La herramienta pregunta por el origen de la API, el correo, la contraseña actual y la nueva. Las claves se ingresan sin eco y no se pasan en argumentos. Acepta HTTPS con certificados verificados o HTTP únicamente en `127.0.0.1`/`::1`; no sigue redirecciones ni usa el proxy heredado. La contraseña nueva debe cumplir la política existente: 15 a 72 caracteres y como máximo 72 bytes UTF-8. El endpoint de la aplicación invalida las sesiones anteriores al cambiar la clave. Ejecuta el procedimiento para cada cuenta que deba conservarse y siga usando una clave conocida.

Si la conexión falla después de enviar el cambio, el resultado puede ser incierto: comprueba si la clave nueva funciona antes de reintentar. El programa protege los argumentos y la salida, pero las credenciales deben existir brevemente en la memoria del proceso y transitan hacia la API; evita capturar el cuerpo de las solicitudes en proxy o registros.

## A. Instalación completamente nueva

1. Crea una base de datos **nueva y sin datos** con el propietario y permisos acordados. No borres ni reutilices otra base. Compila el backend con `mvn clean package`; las pruebas de integración requieren Docker y PostgreSQL de prueba.
2. Desde una terminal interactiva ejecuta:

   ```bash
   JAR='target/creditos-vehiculares-backend-1.0.1.jar'
   java -Dloader.main=pe.sotomayor.creditos.bootstrap.InitialAdminBootstrap \
     -cp "$JAR" org.springframework.boot.loader.launch.PropertiesLauncher
   ```

3. Elige `INICIALIZAR`. Indica la URL JDBC sin credenciales y el usuario de PostgreSQL; introduce su contraseña sin eco. El programa muestra el nombre de la base y el servidor, y solicita escribir el nombre de la base como confirmación. Verifica ambos antes de continuar.
4. Introduce los datos reales de la sucursal y del primer administrador; elige y confirma una contraseña nueva. Se aplican las validaciones de los DTO habituales y se crea el hash BCrypt localmente. La base recibe el hash, no la contraseña en texto claro. Se crean un rol administrativo con todos los permisos del catálogo, una sucursal y una cuenta, en una transacción.
5. La herramienta rechaza bases con datos de aplicación. Si cancelas después de crear el esquema pero antes de guardar el administrador, puedes ejecutar `INICIALIZAR` nuevamente sobre esa base preparada: verifica Flyway y que no existan datos. Si hubo una interrupción después de enviar la operación, revisa el estado antes de reintentar. No emplees este camino para añadir otro administrador a una base con datos.
6. Configura el servicio con secretos propios del entorno, inicia el backend y comprueba el acceso y los permisos. Crea las demás cuentas mediante las funciones disponibles de la aplicación y asigna únicamente los permisos necesarios.

## B. Transición conservando los datos actuales

Este camino prepara una **segunda base** en el mismo servidor PostgreSQL. El procedimiento siguiente cubre el origen anterior a la configuración global con el catálogo de 19 permisos y un esquema compatible para los demás datos. Si el origen ya contiene `company_settings` o `credit_policy_settings`, prepara una restauración que conserve sus filas y versiones. La carga directa de esas tablas chocaría con las filas que V10 inicializa en el destino. Identifica por separado los datos de otros esquemas y las modificaciones locales de esquema.

### 1. Rotar claves y disponer de respaldo

Con el servicio actual en funcionamiento, cambia las claves conocidas como se indica arriba. Luego coordina una ventana de mantenimiento y detén **todos** los procesos que escriben o consumen secuencias de la base de origen, incluidos el backend, trabajos adicionales y sus conexiones. El servicio anterior y los escritores deben permanecer detenidos hasta terminar la comparación o decidir volver a la base original.

Genera y comprueba un **respaldo completo independiente y actualizado** mediante tu procedimiento habitual. Mantén una copia protegida aparte del archivo temporal de transferencia. No continúes sin verificar el respaldo. La restauración de abajo necesita una cuenta PostgreSQL superusuario para deshabilitar temporalmente disparadores de integridad y validarlos después.

### 2. Identificar origen y crear destino

Sustituye los tres valores por los nombres reales verificados; origen y destino deben ser bases distintas del mismo servidor local. Comprueba que el destino todavía no exista y que `DUENO_DB` sea el propietario acordado, antes de crearlo. Usa `template0` para no heredar datos ajenos:

```bash
ORIGEN='REEMPLAZAR_BASE_ORIGEN'
DESTINO='REEMPLAZAR_BASE_NUEVA'
DUENO_DB='REEMPLAZAR_ROL_DUENO'
HERRAMIENTAS='/ruta/a/Etapa 4 - Inicializacion segura/backend/archivos/scripts/inicializacion'

sudo -u postgres psql -h /var/run/postgresql -X -d "$ORIGEN" \
  -c "SELECT current_database(), pid, usename, application_name, state FROM pg_stat_activity WHERE datname=current_database() AND pid<>pg_backend_pid();"

test -n "$ORIGEN" && test -n "$DESTINO" && test "$ORIGEN" != "$DESTINO" && \
  sudo -u postgres createdb -h /var/run/postgresql --template=template0 --owner="$DUENO_DB" "$DESTINO"
```

Identifica cualquier conexión restante y su proceso; no cierres sesiones ajenas sin coordinación. Verifica también que no haya datos de aplicación fuera de `public`.

### 3. Preparar únicamente el esquema nuevo

Ejecuta el comando de consola de la sección A y elige **`PREPARAR`**. Conéctate a `DESTINO`, verifica el servidor y confirma su nombre. Aplica las migraciones, pero no crea administrador, roles ni sucursales. No ejecutes `INICIALIZAR` en esta ruta: esos datos se restaurarán con sus ID originales.

Confirma que el esquema en origen y destino coincide antes de copiar datos. Los siguientes archivos se crean en un directorio temporal privado del usuario y contienen solo definiciones de esquema; aun así, trátalos como información interna. Se omiten propietarios y privilegios en esta comparación, por lo que deben verificarse por separado antes del cambio de servicio.

```bash
umask 077
REVISION="$(mktemp -d /tmp/creditos-revision-XXXXXX)"
sudo -u postgres pg_dump -h /var/run/postgresql --schema-only --schema=public --no-owner --no-privileges -d "$ORIGEN" > "$REVISION/origen.sql"
sudo -u postgres pg_dump -h /var/run/postgresql --schema-only --schema=public --no-owner --no-privileges -d "$DESTINO" > "$REVISION/destino.sql"
sed '/^\\restrict /d; /^\\unrestrict /d' "$REVISION/origen.sql" > "$REVISION/origen-normalizado.sql"
sed '/^\\restrict /d; /^\\unrestrict /d' "$REVISION/destino.sql" > "$REVISION/destino-normalizado.sql"
diff -u "$REVISION/origen-normalizado.sql" "$REVISION/destino-normalizado.sql"
```

En este escenario se esperan las tablas nuevas `company_settings` y `credit_policy_settings`, además de la ampliación del CHECK de permisos. Verifica de forma independiente las diferencias adicionales antes de restaurar y conserva el historial Flyway del destino. Contrasta también propietarios, GRANT, configuraciones de base, extensiones y políticas locales. La comparación omite propietarios y privilegios.

### 4. Exportar y restaurar solo en el destino

Comprueba otra vez que todos los escritores y consumidores de secuencias estén detenidos. Este respaldo de transferencia contiene datos sensibles: se crea bajo un directorio temporal privado del usuario `postgres`. No sustituye el respaldo completo independiente.

```bash
DIR_PG="$(sudo -u postgres mktemp -d /tmp/creditos-datos-XXXXXX)"
sudo -u postgres psql -h /var/run/postgresql -X -qAt -d "$ORIGEN" < "$HERRAMIENTAS/inventario.sql" > "$REVISION/inventario-origen.txt"
sudo -u postgres pg_dump -h /var/run/postgresql --format=custom --data-only --schema=public \
  --exclude-table-data=public.flyway_schema_history \
  --exclude-table-data=public.security_admin_guard \
  --file="$DIR_PG/datos.dump" --dbname="$ORIGEN"
sudo -u postgres pg_restore --list "$DIR_PG/datos.dump" > "$REVISION/contenido-respaldo.txt"
```

Revisa la lista y confirma que se incluyan los datos y estados de secuencia esperados, incluidos los de numeración comercial. Se excluyen los datos del historial Flyway y de la fila singleton de control: la base nueva ya tiene sus propias versiones correctas. Si cualquier paso falla, detente.

Antes de cargar, trabaja con una copia de los scripts de la entrega y apunta `HERRAMIENTAS` a esa copia. En `verificar_destino.sql`, añade `company_settings` y `credit_policy_settings` a la lista de tablas excluidas del escaneo genérico. Comprueba por separado que cada tabla contiene una sola fila, con `singleton = 1`, `version = 0`, `updated_at IS NULL` y `updated_by IS NULL`. Conserva la verificación de los nombres de base y de ausencia de otros datos.

```bash
sudo -u postgres psql -h /var/run/postgresql -X -v ON_ERROR_STOP=1 \
  -v origen="$ORIGEN" -v destino="$DESTINO" -d "$DESTINO" < "$HERRAMIENTAS/verificar_destino.sql"
```

Solo si el preflight y la comparación de esquema terminaron correctamente, carga el respaldo:

```bash
sudo -u postgres pg_restore -h /var/run/postgresql --data-only --disable-triggers \
  --single-transaction --no-owner --no-acl --dbname="$DESTINO" "$DIR_PG/datos.dump"
```

La desactivación temporal de disparadores permite restaurar la relación circular entre sucursal y responsable. Las restricciones de claves foráneas deben comprobarse después: volver a habilitar disparadores no valida por sí solo las filas existentes. PostgreSQL requiere superusuario para esta opción. Si falla o se interrumpe, conserva el origen intacto y descarta el destino de pruebas antes de volver a prepararlo: las secuencias pueden cambiar aunque la transacción falle.

### 5. Validar antes de usar el destino

Después de restaurar una base con el catálogo anterior de 19 permisos, concede `settings:read`, `settings:write` y `dashboard:all-branches` a los roles que ya tenían el catálogo completo. Ejecuta esta sentencia únicamente en el destino verificado. El conteo identifica el catálogo anterior por la clave única y el CHECK de permisos.

```sql
WITH roles_completos AS (
    SELECT role_id FROM public.role_permissions
    WHERE permission NOT IN ('settings:read', 'settings:write', 'dashboard:all-branches')
    GROUP BY role_id
    HAVING count(*) = 19
)
INSERT INTO public.role_permissions (role_id, permission)
SELECT role_id, permission FROM roles_completos
CROSS JOIN (VALUES ('settings:read'), ('settings:write'), ('dashboard:all-branches')) AS nuevos(permission)
ON CONFLICT (role_id, permission) DO NOTHING;
```

Si el origen ya tenía el catálogo de 21 permisos, la V2 de una base nueva permite almacenar `dashboard:all-branches`. Al restaurar datos, verifica que los roles administrativos reciban también ese permiso para conservar el catálogo completo. La restauración de permisos anteriores no lo asigna automáticamente. Si la base ya ejecutó una versión diferente de V2, revisa el historial y planifica la transición por separado antes de desplegar.

En una copia del validador de la entrega de inicialización segura, actualiza el conteo del catálogo completo que aparece en el `SELECT count(*)` de permisos a 22. Revisa en el inventario las dos filas nuevas de configuración y las tres concesiones adicionales por rol con el catálogo anterior completo.

```bash
sudo -u postgres psql -h /var/run/postgresql -X -v ON_ERROR_STOP=1 \
  -d "$DESTINO" < "$HERRAMIENTAS/validar_restauracion.sql"
sudo -u postgres psql -h /var/run/postgresql -X -qAt -d "$DESTINO" \
  < "$HERRAMIENTAS/inventario.sql" > "$REVISION/inventario-destino.txt"
diff -u "$REVISION/inventario-origen.txt" "$REVISION/inventario-destino.txt"
```

La validación comprueba los disparadores internos, las claves foráneas del esquema actual, las secuencias de ID y la existencia de un administrador activo con el catálogo completo. Si detecta una forma nueva de clave foránea que no sabe validar, se detiene. La comparación cubre conteos y valores de secuencias, incluidas las de numeración comercial; **no prueba que cada campo de cada fila sea idéntico**. Compara además una muestra representativa de clientes, vehículos, sucursales, responsables y auditoría entre origen y destino, y prueba el inicio de sesión con las claves nuevas.

Verifica propietarios, permisos, parámetros de base y conexión/TLS. Prueba el JAR nuevo y el frontend en un entorno controlado apuntando al destino: autenticación, listado y registro de clientes y vehículos, y simulación de crédito. No uses credenciales reales en scripts de prueba ni logs. Si cualquier verificación falla, no cambies el servicio y conserva la base anterior y el respaldo completo. Solo después de que el responsable valide el resultado, programa el cambio de conexión del servicio y conserva el procedimiento de retorno.

## Verificaciones de desarrollo

```bash
mvn clean test
python3 -m unittest discover -s "$HERRAMIENTAS" -p 'test_*.py' -v
```

Las pruebas de migración e inicialización usan PostgreSQL temporal y datos ficticios. Las pruebas Python de la entrega cubren la herramienta de cambio de contraseña. Para cada transición, ensaya la restauración con una copia aislada y comprueba los datos y las secuencias antes del cambio de servicio.
