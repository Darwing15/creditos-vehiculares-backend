# Reportes operativos

El Centro de Reportes consulta datos de la sucursal de la sesión. El backend resuelve la sucursal mediante `CurrentBranchProvider` y aplica el filtro en PostgreSQL tanto para la vista como para las descargas. El módulo utiliza las tablas existentes de Créditos, Solicitudes y Cobranza.

## API

| Tipo | Fechas | Permiso |
| --- | --- | --- |
| `PLACEMENTS` | `from` y `to` | `credit-applications:read` |
| `ARREARS` | `to` | `payments:read` |
| `ADVISORS` | `from` y `to` | `credit-applications:read` |

- `GET /api/reports/{tipo}` devuelve `columns`, `rows` y `totalElements`. Cada columna define `label` y `type`. Las filas siguen el mismo orden de las columnas.
- `page` empieza en cero y por defecto vale 0. `size` acepta de 1 a 100 y por defecto vale 20.
- `GET /api/reports/{tipo}/export` recibe las mismas fechas y `format=XLSX` o `format=PDF`. La consulta de exportación incluye todas las filas hasta un máximo de 10 000. Cuando el filtro supera el máximo, la API devuelve 400 con `REPORT_EXPORT_LIMIT_EXCEEDED`.
- Las fechas usan `AAAA-MM-DD`, incluyen el día de inicio y de fin y se interpretan en `America/Lima`. El último día permitido es el día comercial actual. La respuesta entrega las fechas de firma en formato ISO y conserva PEN y USD por separado.
- Vista y descarga ejecutan consultas independientes. Una operación registrada entre ambas puede cambiar las filas o importes de la descarga.

## Definición de los reportes

**Colocación de Créditos.** Créditos formalizados según fecha de firma, incluidos los liquidados. Presenta el capital financiado y la suma del interés compensatorio pactado en las cuotas del cronograma. Los nombres de clientes o vehículos retirados se muestran con una etiqueta de catálogo.

**Reporte de Mora y Carteras.** Agrupa las cuotas por crédito y tramo de atraso de 1 a 30, 31 a 60, 61 a 90 y 91 días o más. Cuenta las cuotas con saldo positivo y vencimiento anterior a la fecha de corte. Suma al saldo actual los abonos posteriores al corte para recuperar el saldo de esa fecha. Los días de mora corresponden a la cuota más antigua de cada tramo. Aplica la visibilidad actual de créditos, cuotas y clientes.

**Eficiencia de Asesores.** Atribuye cada solicitud ingresada dentro del período al usuario que la registró. Cuenta como aprobadas las solicitudes de ese grupo cuya resolución aprobatoria ocurrió hasta el final del período. Ordena por porcentaje de aprobación y cantidad ingresada. Las solicitudes cuyo creador no está disponible se agrupan como «Sin asesor registrado».

Las descargas se generan a demanda. Excel conserva fechas, montos y porcentajes como valores editables. El PDF repite los encabezados en cada página.
