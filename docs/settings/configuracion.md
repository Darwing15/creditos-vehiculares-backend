# Configuración del sistema

Los ajustes son globales. El backend administra la configuración por secciones desde `/api/settings`. El catálogo de roles controla el acceso. La edición registra al último usuario y la fecha, y compara la versión que cargó el operador para impedir que dos ediciones se sobrescriban.

| Operación | Permiso | Contrato |
| --- | --- | --- |
| GET /company | `settings:read` | Devuelve `legalName`, `taxId`, `fiscalAddress` y `version`. |
| PUT /company | `settings:write` | Recibe los mismos campos. El RUC contiene 11 dígitos. La identidad y el domicilio se guardan en mayúsculas. |
| GET /credit-policy | `settings:read` | Devuelve el plazo máximo, la versión y las reglas de interés vigentes. El tope superior de cada tramo es exclusivo y `null` señala el tramo abierto. |
| PUT /credit-policy | `settings:write` | Recibe `maxInstallments` de 1 a 12 y `version`. Devuelve la política actualizada. |
| GET /credit-limits | `credit-applications:create` | Devuelve `maxInstallments` para el formulario de nuevas solicitudes. |
| GET /integrations | `settings:read` | Devuelve `factilizaEnabled`. Indica si el backend permite nuevas consultas externas de DNI. |

Si una versión de edición quedó atrasada, la API devuelve HTTP 409 con `CONCURRENT_MODIFICATION`. Al abrir una nueva solicitud, el formulario carga el plazo vigente. El backend valida ese plazo al simular y al registrar. La formalización usa el plazo y la tasa compensatoria ya pactados en la solicitud.

V10 toma la identidad y el domicilio de la plantilla de contrato de Inversiones Sotomayor E.I.R.L. El catálogo web de vehículos cotiza en soles. Los datos fiscales se administran desde esta pantalla y están disponibles para un futuro consumidor de contratos o comprobantes.

Las reglas BR-518, BR-519 y BR-520 describen el plazo mensual, la cuota inicial y las tasas compensatorias por tramo. El reporte de tasas toma los tramos del mismo calculador que usa el flujo de crédito. La tasa diaria de mora de 1 % proviene de la formalización vigente y de BR-523. La plantilla contractual registra 0,044 %, por lo que la tasa se presenta en modo de consulta hasta que se unifique el criterio.

Factiliza conserva sus propiedades privadas y el procedimiento de reinicio del backend. Consultar el estado devuelve el valor configurado en el servidor. Central de riesgo y SMS figuran como pendientes. [Operación de Factiliza](../customers/factiliza-dni.md)

La instalación y la transición de bases que ya registraron V10 se describen en [Inicialización y despliegue](../inicializacion-y-despliegue.md).
