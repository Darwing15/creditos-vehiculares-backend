# Cobranza de cuotas

Cobranza consulta cuotas exigibles de la sucursal autenticada y registra abonos al saldo contractual. Usa `America/Lima` para determinar el día comercial. Los importes se conservan separados por moneda.

## Cartera

`GET /api/collections` requiere `payments:read`. Devuelve `date`, `items`, `totalElements` y `totals`. La lista incluye cuotas de créditos vigentes (`ACTIVE` o `IN_ARREARS`) con saldo positivo y vencimiento hasta la fecha comercial de hoy, sujeto a la visibilidad del cliente, crédito y cuota. Los totales de sucursal se calculan por moneda con independencia de la búsqueda y el tramo seleccionados.

| Parámetro | Contrato |
| --- | --- |
| `search` | Hasta 150 caracteres. Busca por nombre de cliente o número de crédito. |
| `band` | `ALL` incluye toda la cartera exigible. `DUE_TODAY` indica 0 días, `LIGHT` de 1 a 8, `MEDIUM` de 9 a 30 y `HIGH` desde 31. |
| `page` | Índice desde 0. Valor predeterminado 0. |
| `size` | De 1 a 100. Valor predeterminado 20. |

## Campana de vencimientos

`GET /api/collections/upcoming?page=0&size=8` requiere `payments:read`. Devuelve `date`, `totalElements` e `items` con cliente, número de crédito y cuota, fecha, moneda y saldo. La página comienza en cero. El tamaño predeterminado es 10, el máximo 50 y con `size=0` se devuelve solo el contador y la fecha con la lista vacía.

Se consultan cuotas con saldo de créditos vigentes de la sucursal autenticada, desde hoy hasta hoy más siete días inclusive en Lima. Los avisos se ordenan por fecha, crédito y cuota. Las cuotas vencidas siguen en la cartera. La consulta no habilita cobros futuros ni genera comunicaciones externas. Los avisos se recalculan al consultar y no tienen marca de leído.

## Registro de un pago

`POST /api/collections/{creditCode}/installments/{number}/payments` requiere `payments:write`. Recibe `requestId` (UUID), `amount` positivo con hasta dos decimales, `method` y, según el medio, `reference` de hasta 100 caracteres. Devuelve HTTP 200 con `code`, `amount`, `balanceAfter`, `currency`, `method` y `paidAt`.

| Medio | Moneda del crédito | Referencia | Caja |
| --- | --- | --- | --- |
| `CASH` | PEN | Ausente o `null` | Registra un ingreso en la sesión abierta de la sucursal. |
| `TRANSFER` | PEN o USD | Número de operación obligatorio | El importe queda registrado en Cobranza. |
| `YAPE` | PEN | Número de operación obligatorio | El importe queda registrado en Cobranza. |

El servidor obtiene la moneda del crédito y fija el momento del pago. Acepta abonos parciales y pagos completos sobre cuotas exigibles. Rechaza sobrepagos, cuotas futuras y pagos nuevos sobre cuotas liquidadas. Al llegar a cero todas las cuotas, el crédito pasa a `PAID_OFF`. Los saldos y pagos de este flujo corresponden al cronograma contractual. El interés moratorio y la cuota inicial quedan fuera de este registro.

El servicio bloquea el crédito y aplica el pago en una transacción. Repetir `requestId` sobre la misma cuota con igual monto, medio y referencia devuelve la confirmación original, incluso si la cuota ya quedó liquidada. Reutilizarlo con otros datos devuelve `PAYMENT_REQUEST_CONFLICT`. Si el ingreso de efectivo falla, también se revierte el abono. Sin sesión abierta, la API devuelve `PAYMENT_CASH_SESSION_REQUIRED`.

Flyway V8 crea `payments`. La fila de pago conserva el saldo resultante, la moneda, el operador y el instante del abono. Para efectivo, el UUID público del pago se usa como clave de reintento del ingreso de Caja. [Caja](../../src/main/java/pe/sotomayor/creditos/cash/README.md)
