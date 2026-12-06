# Formalización de créditos para pruebas

El flujo implementado registra un crédito y su cronograma a partir de una solicitud aprobada. La operación escribe en la base conectada. Su uso sigue limitado a datos de prueba hasta validar el calendario y las condiciones contractuales. El aviso en pantalla es informativo.

## Flujo y permisos

1. `GET /api/credit-applications/{applicationCode}/schedule-preview`, con `credit-applications:read`, devuelve la distribución estimada de capital e interés de una solicitud aprobada de la sucursal autenticada. No contiene fechas ni guarda datos.
2. `POST /api/credit-applications/{applicationCode}/formalized-credit`, con `credit-applications:resolve`, recibe `contractSignedAt` (instante ISO 8601 con zona), `firstDueDate` (fecha ISO) y `signedContractConfirmed: true`. Devuelve 201 con el crédito y las cuotas guardadas. La confirmación es una declaración del operador: no se verifica ni almacena el documento firmado.
3. `GET /api/credit-applications/{applicationCode}/formalized-credit`, con `credit-applications:read`, consulta el crédito y las cuotas almacenadas para la solicitud y sucursal autenticadas.

La autorización reutiliza provisionalmente los permisos existentes de resolución y lectura. El usuario debe disponer también de lectura para acceder a la pantalla. Se debe validar con el negocio si formalizar requiere un permiso distinto o segregación de funciones.

El backend bloquea la solicitud y luego el vehículo; exige solicitud aprobada, cliente activo de la sucursal y vehículo reservado de la misma sucursal. Conserva las condiciones guardadas en la solicitud, crea un crédito activo, genera sus cuotas y cambia el vehículo a vendido en una transacción. La restricción única existente y la comprobación que incluye eliminados impiden otro crédito para la misma solicitud. Si se pierde la respuesta del POST, consultar el crédito antes de reintentar; un segundo POST devuelve 409. Las secuencias pueden tener huecos por reversiones.

## Supuestos expresamente pendientes de validación

- Se guarda 1,00 % de mora **diaria** siguiendo la regla de negocio documentada; no se calcula ni cobra mora. El contrato disponible contiene otra tasa, por lo que debe conciliarse antes de usarlo en operaciones reales. El esquema guarda solo dos decimales para esa tasa: no representa exactamente 0,044 %.
- La primera fecha debe ser posterior a la fecha de firma en zona `America/Lima` y no ser domingo. La firma no puede estar en el futuro. La interfaz interpreta la hora introducida en la zona del equipo y envía el instante UTC.
- Las fechas posteriores conservan el día nominal mensual y se desplazan al siguiente día hábil cuando corresponde. Si el día nominal no existe, se parte del primer día del mes siguiente. El calendario de formalización usa lunes a sábado con un conjunto vacío de feriados y aplica la validación de primera fecha posterior a la firma. El flujo aún tiene pendientes los feriados de BR-606, las ventanas semanales de BR-605 y la vista previa con fechas.
- La cuota inicial se conserva como condición pactada y queda pendiente su verificación de cobro. El crédito nace en `ACTIVE`. Después, Cobranza registra abonos de cuotas y cambia el crédito a `PAID_OFF` cuando se liquida todo el cronograma. La mora se consulta por vencimiento y saldo, sin una transición automática a `IN_ARREARS`. [Cobranza](../payments/cobranza.md)
- El cálculo aplica interés mensual al monto financiado original, redondea según el dominio existente y concilia la última cuota. La vista previa y el cronograma usan los términos guardados, sin recalcular la tasa vigente. La suma expuesta en la vista previa incluye solo capital e interés compensatorio, no mora ni otros cargos.
- Para plazos de cinco cuotas o más, el calculador actual aplica 1,30 % mensual desde 13 500, con tramo superior abierto. La confirmación comercial para montos superiores a 15 500 sigue pendiente.

## Datos y errores

La formalización usa `credits` e `installments`, sus secuencias y las restricciones de V6 y V7. La consulta de existencia incluye créditos eliminados lógicamente porque la restricción única también los incluye. La solicitud conserva el estado `APPROVED` y el vínculo identifica el crédito formalizado.

La ruta devuelve 404 si la solicitud o el crédito no son visibles en la sucursal; 409 si la solicitud no está aprobada o ya fue formalizada; 400 ante confirmación ausente, fechas inválidas o distribución inviable; 401/403 según autenticación y permisos. Los mensajes de fecha son orientativos: también se rechaza la firma futura y la primera fecha que no sea posterior a la firma.

La vista de crédito muestra el saldo contractual de cada cuota. El precio, la tasa compensatoria y las demás condiciones proceden de la solicitud registrada, sin aplicar cambios posteriores del catálogo ni del máximo de cuotas configurado.

## Verificación

Las pruebas enfocadas cubren cálculo y coherencia con el generador existente, permisos HTTP, validación, aislamiento por sucursal, persistencia, duplicados concurrentes y rollback ante falla de generación. El navegador usa respuestas API simuladas; no es una prueba integral con frontend y backend reales. La prueba de persistencia utiliza PostgreSQL 17 temporal con Testcontainers y datos sintéticos.
