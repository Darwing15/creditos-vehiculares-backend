# Módulo Caja

Administra sesiones de efectivo en soles por sucursal. `CashSession` protege el saldo y el arqueo. `CashTransaction` registra ingresos y egresos con su usuario responsable y permanece inmutable.

Cada endpoint de `CashController` delega a un caso de uso de `application.usecase`, implementado en `application.service`. MapStruct convierte las entidades y totales del dominio a los DTOs de respuesta.

| Caso de uso | Responsabilidad |
| --- | --- |
| `ListCashSessions` | Consulta las 20 sesiones más recientes con su saldo y arqueo. |
| `ListCashTransactions` | Pagina los movimientos de una sesión de la sucursal autenticada. |
| `OpenCashSession` | Abre una sesión con el efectivo inicial. |
| `RegisterCashTransaction` | Registra un movimiento en la sesión y verifica el saldo de los egresos. |
| `CloseCashSession` | Registra el efectivo contado cuando el arqueo coincide con la cantidad de movimientos revisados. |

Los repositorios de dominio extienden `BaseRepository` y Spring Data JPA los implementa. El adaptador PostgreSQL implementa el puerto `CashBranchLock` y mantiene el bloqueo de sucursal hasta que termina la transacción de escritura. Las claves de reintento permiten repetir una operación con los mismos datos sin duplicarla. La migración `V9__cash_module.sql` crea las tablas con la auditoría y el borrado lógico de `SoftDeleteEntity`.

El módulo obtiene la sucursal y el usuario de los puertos compartidos de seguridad. La API requiere `cash:read` para consultar y `cash:write` para operar.

## Cobros en efectivo

Cobranza invoca `RegisterCashCollectionUseCase` en la misma transacción que aplica el abono en efectivo. La sesión debe estar abierta y pertenecer a la sucursal autenticada. El ingreso usa el UUID público del pago como clave de reintento. Transferencias y Yape se registran en Cobranza sin modificar el efectivo de la sesión. [Cobranza](../../../../../../../docs/payments/cobranza.md)
