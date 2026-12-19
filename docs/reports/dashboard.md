# Dashboard por sede y consolidado

El Dashboard usa la sucursal de la sesión por defecto. El selector afecta solo al resumen, su historial y el CSV. La sede operativa de la sesión permanece igual para Caja, Cobranza, la campana y los demás módulos.

## Permisos y actualización

En bases nuevas, V2 admite `dashboard:all-branches` en el catálogo de 22 permisos. La inicialización del primer administrador le asigna el catálogo completo. En las pruebas, V10.1 concede esos permisos al rol ADMIN. Las bases que ya ejecutaron una V2 anterior requieren una transición específica antes del despliegue. Desplegar el backend antes del frontend y renovar la sesión para obtener el perfil actualizado.

Dos cuentas pueden compartir el rol ADMIN y todas sus atribuciones. Para un lector, crear por ejemplo el rol SUPERVISOR en Usuarios → Roles y permisos y asignarlo a una cuenta con correo propio y sede operativa activa. Conceder `dashboard:all-branches` y una o ambas lecturas según los bloques deseados. Esas lecturas también habilitan las consultas locales correspondientes de Créditos, Cobranza y Reportes. El selector no necesita permisos de administración de sucursales ni concede escrituras.

## Consultas

- `GET /api/dashboard/branches` requiere el permiso multisede y al menos una de las dos lecturas. Devuelve únicamente `id`, `code`, `name` y `active` de las sedes no eliminadas. Las sedes inactivas conservan sus datos históricos.
- En resumen e historial se puede omitir `branch` para la sede de sesión. Una selección explícita, por ejemplo `?branch=2` o `?branch=ALL`, requiere el permiso multisede adicional. Un lector local recibe 403. Una sede inexistente o eliminada devuelve 404 al lector autorizado.
- `GET /api/dashboard` devuelve `date` en formato ISO y dos bloques. `credit` requiere `credit-applications:read` y `collections` requiere `payments:read`. El bloque sin permiso es `null`. Sin ninguno de los dos permisos la API devuelve 403.
- `GET /api/dashboard/payments?page=0&size=20` requiere `payments:read`. Devuelve `items` y `totalElements` para la selección. La página comienza en cero y el tamaño admite de 1 a 100. Los pagos se ordenan por fecha e identificador descendentes.
- Cada fila de pago devuelve código, sede de origen (`branchName`), cliente, número de crédito, cuota, moneda, importe, medio y fecha. Para clientes retirados del catálogo, el nombre se devuelve como `null`. La fecha de pago conserva un offset ISO.

## Cálculo de los indicadores

| Indicador | Criterio |
| --- | --- |
| Créditos activos | Créditos vigentes en estado `ACTIVE` o `IN_ARREARS`, con exclusión lógica aplicada. |
| Ventas totales | Créditos formalizados de las sedes seleccionadas, incluidos los liquidados y excluidos los eliminados lógicamente. |
| Evolución de ventas | Suma de precios de venta contractuales por mes de firma. Incluye el mes actual y los cinco anteriores, con ceros en los meses sin ventas. |
| Cuotas en mora | Cuotas con saldo positivo, de créditos vigentes, cuyo vencimiento es anterior al día comercial. Usa el mismo criterio de visibilidad del cliente que la cartera de Cobranza. |
| Ingresos del mes | Pagos de cuotas registrados durante el mes comercial. Incluye efectivo, transferencia y Yape. La cuota inicial y los movimientos manuales de Caja quedan fuera de este indicador. |
| Últimas cobranzas | Los tres pagos de cuotas más recientes de las sedes seleccionadas, independientemente de su fecha de vencimiento. |

La fecha comercial y los límites mensuales se calculan en `America/Lima`. Los importes en PEN y USD se conservan en su moneda original. El gráfico permite seleccionar la moneda. La exportación CSV utiliza el resumen que está visible y sus tres pagos recientes. El historial recorre los pagos registrados desde Cobranza.
