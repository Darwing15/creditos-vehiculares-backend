# Dashboard de la sucursal

El módulo `reports` expone un resumen de créditos y cobranzas para la sucursal de la sesión. El controlador recibe las autoridades verificadas por Spring Security. Los casos de uso toman la sucursal de `CurrentBranchProvider` y usan una proyección PostgreSQL de solo lectura.

## Consultas

- `GET /api/dashboard` devuelve `date` en formato ISO y dos bloques. `credit` requiere `credit-applications:read` y `collections` requiere `payments:read`. El bloque sin permiso es `null`. Sin ninguno de los dos permisos la API devuelve 403.
- `GET /api/dashboard/payments?page=0&size=20` requiere `payments:read`. Devuelve `items` y `totalElements` para toda la sucursal. La página comienza en cero y el tamaño admite de 1 a 100. Los pagos se ordenan por fecha e identificador descendentes.
- Cada fila de pago devuelve código, cliente, número de crédito, cuota, moneda, importe, medio y fecha. Para clientes retirados del catálogo, el nombre se devuelve como `null`. La fecha de pago conserva un offset ISO.

## Cálculo de los indicadores

| Indicador | Criterio |
| --- | --- |
| Créditos activos | Créditos vigentes en estado `ACTIVE` o `IN_ARREARS`, con exclusión lógica aplicada. |
| Ventas totales | Créditos formalizados de la sucursal, incluidos los liquidados y excluidos los eliminados lógicamente. |
| Evolución de ventas | Suma de precios de venta contractuales por mes de firma. Incluye el mes actual y los cinco anteriores, con ceros en los meses sin ventas. |
| Cuotas en mora | Cuotas con saldo positivo, de créditos vigentes, cuyo vencimiento es anterior al día comercial. Usa el mismo criterio de visibilidad del cliente que la cartera de Cobranza. |
| Ingresos del mes | Pagos de cuotas registrados durante el mes comercial. Incluye efectivo, transferencia y Yape. La cuota inicial y los movimientos manuales de Caja quedan fuera de este indicador. |
| Últimas cobranzas | Los tres pagos de cuotas más recientes de la sucursal, independientemente de su fecha de vencimiento. |

La fecha comercial y los límites mensuales se calculan en `America/Lima`. Los importes en PEN y USD se conservan en su moneda original. El gráfico permite seleccionar la moneda. La exportación CSV utiliza el resumen que está visible y sus tres pagos recientes. El historial recorre los pagos registrados desde Cobranza.

El dashboard usa las tablas de las migraciones V6, V7 y V8 y los permisos ya existentes. La entrega no agrega migraciones.
