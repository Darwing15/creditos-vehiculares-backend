# Fechas y presentación del cronograma

El frontend interpreta los instantes de resolución en zona `America/Lima` y muestra los vencimientos como `DD/MM/YYYY`. Una fecha de vencimiento es una fecha de calendario: no se transforma a una zona horaria, por lo que no cambia de día según el equipo.

En las respuestas de crédito se define el contrato JSON siguiente:

- `CreditApplicationResponse.resolvedAt`: cadena ISO 8601 con zona, o `null`; alcanza a detalles, resolución y listados que reutilizan ese DTO.
- `FormalizedCreditResponse.contractSignedAt`: cadena ISO 8601 con zona.
- `FormalizedCreditResponse.installments[].dueDate`: cadena ISO `YYYY-MM-DD`, sin hora ni zona.

El cambio se limita a esos campos mediante anotaciones de los DTO; no modifica el `ObjectMapper` global ni otros campos temporales. Es un cambio del formato JSON para cualquier otro cliente de estas respuestas, que debe adaptarse antes de actualizar el backend. La aplicación web acepta también el contrato anterior: segundos Unix decimales para resolución y arreglos `[año, mes, día]` para vencimientos. Si no puede interpretar la resolución, muestra un aviso. Si un vencimiento es inválido, lo señala y deshabilita la impresión.

El botón **Imprimir cronograma** aparece en un crédito ya guardado. Abre la impresión del navegador con una hoja específica que conserva el número de crédito, moneda, cuotas, saldos y advertencias de prueba. Imprimir o guardar en PDF no registra pagos ni modifica datos. El diseño se verificó con Chromium en A4 y 12 cuotas; comprobar el navegador e impresora utilizados por el negocio. La impresión no acredita firma ni reemplaza al contrato.

Las pruebas HTTP usan `JacksonConfig` real y MockMvc; las pruebas de frontend cubren ambos formatos, fechas inválidas, impresión y aislamiento de la página impresa. La impresión sigue los supuestos provisionales descritos en `formalizacion-propuesta.md`; no cambia la mora ni el calendario de feriados. No se modifica la base de datos.
