# Catálogo de errores accionables: textos y acciones (R5, oleada 2)

Fuente: `core/network/src/main/java/com/bendey/restaurant/core/network/error/ErrorCatalog.kt` (Android).
Tauri debe copiar estas cadenas TAL CUAL a `src/utils/errorCatalog.ts` (mismas claves, mismo texto, mismo orden).
Este archivo se regenera desde el catálogo (`BENDEY_WRITE_ERROR_COPY=1 ./gradlew :core:network:testDebugUnitTest --tests '*ErrorCopyDocGenerator*'`) y `ErrorCatalogTest.copyDocumentMatchesCatalog` falla si se desalinea.

Reglas (UX-REDESIGN §15.2-§15.4): tuteo, sin jerga; todo error de comanda, cobro, caja y anulación dice SI LA OPERACIÓN SE REALIZÓ O NO; todo error lleva al menos una acción; el código de soporte (`CODE · HTTP n · clase`) va en un detalle plegable con Copiar, nunca en el mensaje. Nunca se reintenta solo una operación no idempotente (cobrar, enviar comanda).

## Orden de resolución

1. `code` del backend (tabla de abajo; `SUMMARY_VOID_*` comparte una entrada).
2. Tipo de fallo de red: sin conexión (la petición NO salió) / timeout o corte (pudo ejecutarse) / TLS / respuesta ilegible / otro.
3. HTTP: 5xx → "problema de nuestro lado" (nunca "conexión"); 401 → sesión vencida (en login: PIN/credenciales); 402 → servicio suspendido; 403/404/409/400 → texto legible del servidor si lo hay, si no la reserva; 429 → espera.
4. Texto `error` del servidor SOLO si es legible: una línea, ≤ 220 caracteres, sin HTML, llaves ni nombres de excepción.
5. Reserva por flujo (tablas de abajo). Nunca "Error" a secas.

## Acciones (etiqueta del botón)

| Clave | Etiqueta |
|---|---|
| `RETRY` | Reintentar |
| `KEEP_ORDER` | Mantener pedido en pantalla |
| `REFRESH` | Actualizar |
| `GO_TABLES` | Ir a Mesas |
| `GO_SALES` | Ver Ventas |
| `OPEN_CASH` | Abrir caja |
| `GO_MY_CASH` | Ir a mi caja |
| `GO_SERIES` | Ir a Series |
| `CHOOSE_BRANCH` | Elegir sucursal |
| `CHANGE_STATION` | Cambiar estación |
| `RELOGIN` | Iniciar sesión |
| `CREATE_PIN` | Crear PIN |
| `BACK_TO_TRY` | Volver a intentar |
| `VIEW_PLANS` | Ver planes |
| `CONTACT_ADMIN` | Hablar con el administrador |
| `CONTACT_SUPPORT` | Contactar a soporte |

## Códigos del backend (code → título → mensaje → acciones)

| code | título | mensaje | acciones |
|---|---|---|---|
| `AUTH_TOKEN_INVALID` | Sesión vencida | Tu sesión venció. Vuelve a iniciar sesión para continuar. | [Iniciar sesión] |
| `AUTH_TOKEN_MISSING` | Sesión vencida | Tu sesión venció. Vuelve a iniciar sesión para continuar. | [Iniciar sesión] |
| `TOKEN_TENANT_INVALID` | Sesión vencida | Tu sesión venció. Vuelve a iniciar sesión para continuar. | [Iniciar sesión] |
| `TENANT_ISOLATION_VIOLATION` | Sesión vencida | Tu sesión venció. Vuelve a iniciar sesión para continuar. | [Iniciar sesión] |
| `AUTH_USER_NOT_FOUND` | Usuario no encontrado | Tu usuario ya no existe en este restaurante. Vuelve a iniciar sesión o habla con tu administrador. | [Iniciar sesión] · [Hablar con el administrador] |
| `BRANCH_REQUIRED` | Falta la sucursal | Elige tu sucursal para continuar. | [Elegir sucursal] |
| `BRANCH_FORBIDDEN` | Sucursal no permitida | No tienes acceso a esa sucursal. Elige otra o habla con tu administrador. | [Elegir sucursal] · [Hablar con el administrador] |
| `SUBSCRIPTION_REQUIRED` | Servicio suspendido | Tu restaurante tiene el servicio suspendido. Avisa al administrador. | [Hablar con el administrador] |
| `TENANT_BLOCKED` | Servicio suspendido | Tu restaurante tiene el servicio suspendido. Avisa al administrador. | [Hablar con el administrador] |
| `PAYMENT_BLOCKED` | Servicio suspendido | Tu restaurante tiene el servicio suspendido. Avisa al administrador. | [Hablar con el administrador] |
| `DOCUMENT_QUOTA_EXCEEDED` | Límite del plan | Llegaste al límite de comprobantes de tu plan este mes. No se emitió el comprobante. | [Ver planes] · [Hablar con el administrador] |
| `ELECTRONIC_BILLING_DISABLED` | Facturación no disponible | Tu plan solo permite notas de venta. No se cobró: elige nota de venta o revisa tu plan. | [Ver planes] · [Volver a intentar] |
| `menu_disabled` | Función desactivada | Esta función está desactivada en tu restaurante. Pídele al administrador que la active. | [Hablar con el administrador] |
| `takeaway_disabled` | Función desactivada | Esta función está desactivada en tu restaurante. Pídele al administrador que la active. | [Hablar con el administrador] |
| `delivery_disabled` | Función desactivada | Esta función está desactivada en tu restaurante. Pídele al administrador que la active. | [Hablar con el administrador] |
| `menu_digital_disabled` | Función desactivada | Esta función está desactivada en tu restaurante. Pídele al administrador que la active. | [Hablar con el administrador] |
| `IDEMPOTENCY_IN_PROGRESS` | La comanda se está enviando | La comanda anterior todavía se está enviando. Espera un momento y vuelve a intentar: no se duplicará. | [Reintentar] |
| `GUESTS_INVALID` | Comensales no válidos | El número de comensales debe estar entre 1 y 99. | [Volver a intentar] |
| `ORDER_EMPTY` | Pedido vacío | El pedido está vacío. Agrega al menos un producto antes de enviarlo a cocina. | [Volver a intentar] |
| `SESSION_CLOSED` | Mesa cerrada | Esta mesa ya fue cerrada o cobrada. Actualiza para ver el estado. | [Actualizar] · [Ir a Mesas] |
| `SESSION_UPDATED` | La mesa cambió | Otra persona modificó esta mesa mientras armabas el pedido. Actualiza para ver lo último y vuelve a intentar. | [Actualizar] |
| `SESSION_NOT_FOUND` | Cuenta no encontrada | No encontramos esta cuenta. Actualiza las mesas para ver el estado. | [Actualizar] · [Ir a Mesas] |
| `SESSION_NOT_OPEN` | Cuenta cerrada | Esta cuenta ya no está abierta. Actualiza para ver el estado. | [Actualizar] · [Ir a Mesas] |
| `SESSION_MOVED` | Cuenta movida | La cuenta ya no está en esa mesa. Actualiza e intenta de nuevo. | [Actualizar] |
| `TABLE_OCCUPIED` | Mesa ocupada | No se pudo abrir la mesa. Puede que otro mozo la acabe de ocupar. Actualiza las mesas. | [Actualizar] |
| `TABLE_NOT_FOUND` | Mesa no encontrada | Esa mesa ya no existe. Actualiza las mesas. | [Actualizar] |
| `TABLE_NOT_AVAILABLE` | Mesa no disponible | La mesa destino no está disponible. Elige otra mesa. | [Volver a intentar] |
| `TABLE_CLOSE_PENDING_BALANCE` | Consumo pendiente | Esta mesa tiene consumo pendiente de cobro. Cóbrala antes de cerrarla. | [Actualizar] |
| `TABLE_CLOSE_PENDING_COMANDAS` | Comandas pendientes | Quedan comandas pendientes en esta mesa. Cóbralas o anúlalas antes de cerrarla. | [Actualizar] |
| `COMANDA_NOT_FOUND` | Comanda no encontrada | No encontramos la comanda. Actualiza para ver el estado. | [Actualizar] |
| `COMANDA_CANCELLED` | Comanda anulada | Esta comanda ya fue anulada. Actualiza para ver el estado. | [Actualizar] |
| `COMANDA_STATUS_BACKWARDS` | Estado no válido | La comanda ya avanzó de estado y no puede retroceder. Actualiza para ver el estado. | [Actualizar] |
| `COMANDA_NOT_IN_ORDER` | Comanda de otra ronda | Una de las comandas ya no pertenece a esta ronda. Actualiza la cocina y vuelve a intentar. | [Actualizar] |
| `COMANDA_ALREADY_DELIVERED` | Comanda entregada | Esta comanda ya fue entregada y no se puede anular. | [Actualizar] |
| `COMANDA_ALREADY_BILLED` | Ya cobrada | Esta comanda ya fue cobrada. Revisa en Ventas el comprobante; no se cobró de nuevo. | [Ver Ventas] · [Actualizar] |
| `COMANDA_NOTHING_TO_BILL` | Nada por cobrar | No hay productos por cobrar en esta mesa. Actualiza para ver el estado. | [Actualizar] |
| `COMANDA_NOT_BILLABLE` | No se puede cobrar | Algunas comandas ya no están disponibles para cobro. No se cobró. Actualiza la mesa y vuelve a intentar. | [Actualizar] |
| `COMANDA_WRONG_SESSION` | No se puede cobrar | Algunas comandas son de otra cuenta. No se cobró. Actualiza la mesa y vuelve a intentar. | [Actualizar] |
| `SALE_EMPTY` | Venta vacía | La venta está vacía. Agrega al menos un producto. No se cobró. | [Volver a intentar] |
| `CART_EMPTY` | Venta vacía | La venta está vacía. Agrega al menos un producto. No se cobró. | [Volver a intentar] |
| `PAYMENT_BELOW_TOTAL` | Pago incompleto | Lo pagado es menor al total de la cuenta. No se cobró. Revisa los montos y vuelve a intentar. | [Volver a intentar] |
| `PAYMENT_REQUIRED` | Falta el pago | Elige al menos un método de pago. No se cobró. | [Volver a intentar] |
| `PAYMENT_METHOD_NO_ACCOUNT` | Método sin cuenta | Este método de pago no tiene una cuenta asociada. No se cobró. Pídele al administrador que lo configure en Caja → Cuentas. | [Hablar con el administrador] |
| `CREDIT_REQUIRES_CUSTOMER` | Falta el cliente | Para vender al crédito elige un cliente. No se cobró. | [Volver a intentar] |
| `CUSTOMER_RUC_INVALID` | RUC no válido | El RUC del cliente solo puede tener números. Corrígelo y vuelve a intentar. No se cobró. | [Volver a intentar] |
| `INVOICE_REQUIRES_RUC` | Falta el RUC | Para emitir factura el cliente necesita un RUC de 11 dígitos. Elige boleta o corrige el cliente. No se cobró. | [Volver a intentar] |
| `SERIES_REQUIRED` | Falta la serie | Esta sucursal no tiene una serie de boleta o factura activa. No se cobró. Pide al administrador que la active. | [Ir a Series] · [Hablar con el administrador] |
| `SERIES_INACTIVE` | Falta la serie | Esta sucursal no tiene una serie de boleta o factura activa. No se cobró. Pide al administrador que la active. | [Ir a Series] · [Hablar con el administrador] |
| `SERIES_NOT_FOUND` | Falta la serie | Esta sucursal no tiene una serie de boleta o factura activa. No se cobró. Pide al administrador que la active. | [Ir a Series] · [Hablar con el administrador] |
| `SERIES_WRONG_BRANCH` | Serie de otra sucursal | La serie elegida es de otra sucursal. Elige una serie de esta sucursal. No se cobró. | [Volver a intentar] · [Ir a Series] |
| `SERIES_INVALID` | Serie no válida | La serie elegida no sirve para este comprobante. Elige otra. | [Volver a intentar] · [Ir a Series] |
| `SERIES_DUPLICATE` | Serie repetida | Ese código de serie ya está en uso. Usa uno distinto. | [Volver a intentar] |
| `CASH_WAITER_NOT_ALLOWED` | Cobro en efectivo no permitido | Los mozos no cobran en efectivo. No se cobró: usa otro método de pago o pide a un cajero que cobre. | [Volver a intentar] |
| `CASH_SESSION_REQUIRED` | Caja cerrada | Para cobrar en efectivo necesitas abrir tu caja. | [Abrir caja] |
| `CASH_SESSION_CLOSED` | Caja cerrada | Tu caja ya está cerrada. Ábrela de nuevo para cobrar o registrar movimientos. | [Abrir caja] · [Actualizar] |
| `CASH_SESSION_FOREIGN_BRANCH` | Caja de otra sucursal | Esa caja es de otra sucursal. Usa la caja de tu sucursal. | [Ir a mi caja] |
| `CASH_SESSION_NOT_FOUND` | Caja no encontrada | No encontramos esa caja. Actualiza e intenta de nuevo. | [Actualizar] · [Ir a mi caja] |
| `CASH_NOT_OWNER` | Caja de otra persona | Solo puedes operar tu propia caja. Abre la tuya o pide a su dueño que lo haga. | [Ir a mi caja] |
| `CASH_ALREADY_OPEN` | Caja ya abierta | Ya tienes una caja abierta en este local. Ciérrala o continúa con ella. | [Ir a mi caja] |
| `CASH_ARQUEO_LOCKED` | Caja ya cerrada | Esta caja ya tiene el conteo registrado y no se puede modificar. | [Actualizar] |
| `CASH_OPENING_INVALID` | Monto no válido | El monto inicial no es un número válido. Corrígelo y vuelve a intentar. | [Volver a intentar] |
| `CASH_OPENING_NEGATIVE` | Monto no válido | El monto inicial no puede ser negativo. Corrígelo y vuelve a intentar. | [Volver a intentar] |
| `CASH_OPENING_TOO_LARGE` | Monto muy alto | El monto inicial es demasiado alto. Revisa que esté bien escrito. | [Volver a intentar] |
| `CASH_METHOD_AMOUNT_INVALID` | Monto no válido | Revisa los montos de Yape, Plin u otros métodos: deben ser números mayores o iguales a 0. | [Volver a intentar] |
| `MOVEMENT_ALREADY_VOIDED` | Movimiento anulado | Este movimiento ya estaba anulado. | [Actualizar] |
| `MOVEMENT_AMOUNT_INVALID` | Monto no válido | El monto debe ser mayor a cero. | [Volver a intentar] |
| `MOVEMENT_NOT_FOUND` | Movimiento no encontrado | No encontramos el movimiento. Actualiza la lista. | [Actualizar] |
| `MOVEMENT_NOT_MANUAL` | No se puede anular aquí | Solo se anulan aquí los ingresos y egresos registrados a mano. Los de ventas o compras se anulan desde su documento. | [Actualizar] |
| `MOVEMENT_NO_CHANGES` | Sin cambios | No hay nada que corregir: los datos son los mismos. | [Volver a intentar] |
| `MOVEMENT_REASON_REQUIRED` | Falta el motivo | Escribe el motivo y vuelve a intentar. | [Volver a intentar] |
| `MOVEMENT_SESSION_CLOSED` | Caja cerrada | La caja de ese movimiento ya está cerrada. Registra un movimiento de corrección en la caja actual. | [Ir a mi caja] |
| `MOVEMENT_TYPE_INVALID` | Tipo no válido | Elige si es un ingreso o un egreso. | [Volver a intentar] |
| `PIN_INCORRECT` | PIN incorrecto | PIN incorrecto. No se hizo ningún cambio. Vuelve a intentar. | [Volver a intentar] |
| `PIN_REQUIRED` | Falta el PIN | Ingresa el PIN de autorización para continuar. | [Volver a intentar] |
| `PIN_NOT_CONFIGURED` | Sin PIN de autorización | Aún no hay PIN de autorización. Pídele al administrador que lo cree en Ajustes → Restaurante. | [Crear PIN] · [Hablar con el administrador] |
| `PIN_LOCKED` | PIN bloqueado | Demasiados intentos. Espera unos minutos o pídele al administrador que restablezca el PIN. | [Hablar con el administrador] |
| `PIN_UNAVAILABLE` | No se pudo verificar el PIN | No pudimos verificar el PIN. No se hizo ningún cambio. Revisa tu conexión y vuelve a intentar. | [Reintentar] |
| `PIN_DUPLICATE` | PIN repetido | Ese PIN ya lo usa otra persona del restaurante. Elige otro. | [Volver a intentar] |
| `PIN_FORMAT_INVALID` | PIN no válido | El PIN debe tener entre 4 y 6 dígitos, solo números. | [Volver a intentar] |
| `CANCEL_REASON_REQUIRED` | Falta el motivo | Escribe el motivo de la anulación y vuelve a intentar. | [Volver a intentar] |
| `ORDER_NOT_FOUND` | Pedido no encontrado | No encontramos el pedido. Actualiza para ver el estado. | [Actualizar] |
| `ORDER_NOT_OPEN` | Pedido no abierto | Solo se pueden anular pedidos abiertos. Actualiza para ver el estado. | [Actualizar] |
| `ORDER_ALREADY_BILLED` | Pedido ya cobrado | Este pedido ya fue cobrado y no se puede anular. Si hay que devolver el dinero, hazlo desde Ventas. | [Ver Ventas] |
| `ORDER_HAS_ITEMS` | El pedido tiene productos | Este pedido todavía tiene productos. Anúlalos primero o anula el pedido completo con el PIN. | [Volver a intentar] |
| `SALE_NOT_FOUND` | Venta no encontrada | No encontramos la venta. Actualiza Ventas para ver el estado. | [Actualizar] · [Ver Ventas] |
| `SALE_ALREADY_CANCELLED` | Venta ya anulada | Esta venta ya estaba anulada. No se hizo ningún cambio. | [Ver Ventas] |
| `SALE_ALREADY_ELECTRONIC` | Ya tiene comprobante | Esta nota ya tiene factura o boleta electrónica, por eso no se puede anular. Usa una nota de crédito. | [Ver Ventas] |
| `SALE_VOID_NEEDS_CREDIT_NOTE` | Usa nota de crédito | Las facturas y boletas se anulan con nota de crédito. No se anuló nada. | [Ver Ventas] |
| `REFUND_ALREADY_DONE` | Ya devuelta | Esta venta ya tiene una devolución registrada. No se devolvió dinero de nuevo. | [Ver Ventas] |
| `REFUND_CONFIRMATION_REQUIRED` | Falta confirmar | Confirma que entregaste el dinero al cliente. No se registró la devolución. | [Volver a intentar] |
| `REFUND_FAILED` | No se pudo devolver | No se pudo registrar la devolución. Antes de volver a intentar, revisa en Ventas si ya quedó registrada; si sigue igual, avisa a soporte. | [Ver Ventas] · [Contactar a soporte] |
| `REFUND_NO_PAYMENT` | Sin cobro que devolver | Esta venta no tiene un cobro registrado que se pueda devolver. | [Ver Ventas] |
| `REFUND_USER_REQUIRED` | Sesión incompleta | No pudimos saber quién registra la devolución. Vuelve a iniciar sesión e intenta de nuevo. | [Iniciar sesión] |
| `SUMMARY_ALREADY_EXISTS` | Ya enviado a SUNAT | La anulación de este comprobante ya fue enviada a SUNAT. Revisa su estado en Ventas. | [Ver Ventas] |
| `LOGIN_PIN_INCORRECT` | PIN incorrecto | PIN incorrecto o no corresponde a esta estación. Vuelve a intentar o cambia de estación. Si aún no tienes PIN, actívalo en Bendey ERP → Usuarios → Perfil restaurante. | [Volver a intentar] · [Cambiar estación] |
| `LOGIN_PIN_FORMAT` | PIN no válido | El PIN debe tener entre 4 y 6 dígitos, solo números. | [Volver a intentar] |
| `LOGIN_PIN_AMBIGUOUS` | PIN repetido | Este PIN está repetido en el sistema. Avisa a tu administrador para que lo cambie. | [Hablar con el administrador] |
| `LOGIN_PIN_RATE_LIMITED` | Demasiados intentos | Demasiados intentos. Espera unos minutos y vuelve a intentar. | [Volver a intentar] |
| `LOGIN_STATION_INVALID` | Estación no válida | Esa estación no existe. Elige tu estación de nuevo. | [Cambiar estación] |
| `COMANDA_VOID_QUANTITY_INVALID` | Cantidad no válida | No se anuló nada. Elige unidades enteras, desde 1 hasta lo que se pidió. | [Volver a intentar] |
| `COMANDA_SPLIT_INVALID` | Cantidad no válida | No se cobró. Revisa las cantidades que elegiste de cada plato: unidades enteras y sin pasar de lo pedido. | [Volver a intentar] |
| `CONTACT_DOC_DUPLICATE` | Contacto repetido | Ya tienes un contacto activo con ese número de documento. Búscalo en la lista. | [Volver a intentar] |
| `CONTACT_DOC_INVALID` | Documento no válido | El número no corresponde al tipo de documento elegido. Revísalo y vuelve a intentar. | [Volver a intentar] |
| `CONTACT_EMAIL_INVALID` | Correo no válido | Revisa el correo electrónico: no tiene un formato válido. | [Volver a intentar] |
| `CONTACT_HAS_DEBT` | Tiene deuda pendiente | Este contacto tiene cuentas por cobrar pendientes. Cóbralas o anúlalas en Bendey ERP antes de eliminarlo. | [Volver a intentar] |
| `CONTACT_PROTECTED` | Contacto protegido | El cliente genérico no se puede eliminar ni desactivar. | [Volver a intentar] |
| `CONTACT_TYPE_INVALID` | Tipo no válido | Elige si el contacto es cliente, proveedor o ambos. | [Volver a intentar] |
| `CREDIT_WALKIN_NOT_ALLOWED` | Elige un cliente | No se registró la venta. Para vender a crédito elige un cliente identificado, no el genérico. | [Volver a intentar] |
| `CXC_PAYMENT_VOID_CASH_REQUIRED` | Abre tu caja | No se anuló nada: el cobro es de una caja ya cerrada. Abre tu caja en esta sucursal y vuelve a intentar. | [Abrir caja] |
| `CXP_HAS_ACTIVE_PAYMENTS` | Compra con pagos | No se anuló la compra porque ya tiene pagos registrados. Anula primero esos pagos en Bendey ERP. | [Volver a intentar] |
| `CXP_SCHEMA_PENDING` | Aún no disponible | Las compras a crédito aún no están disponibles para este restaurante; intenta de nuevo en unos minutos. | [Actualizar] |
| `DASHBOARD_UNAVAILABLE` | No se pudo cargar | No se pudieron cargar los datos del resumen. Vuelve a intentar en unos segundos. | [Reintentar] |
| `INVALID_DATE` | Fecha no válida | Revisa las fechas elegidas y vuelve a intentar. | [Volver a intentar] |
| `INVALID_PAGINATION` | No se pudo cargar | No se pudo cargar la lista de productos. Actualiza; si sigue igual, avisa a soporte. | [Actualizar] · [Contactar a soporte] |
| `PRODUCTS_UNAVAILABLE` | No se pudo cargar | No se pudieron cargar los productos. Vuelve a intentar en unos segundos. | [Reintentar] |
| `PRODUCT_SCOPE_UNAVAILABLE` | Aún no disponible | Esta opción aún no está disponible para este negocio; intenta de nuevo en unos minutos. | [Actualizar] |
| `PRODUCT_APP_REQUIRED` | Elige dónde se ve | No se guardó. El producto debe verse al menos en una aplicación. | [Volver a intentar] |
| `PRODUCT_SERVICE_ERP_ONLY` | Es un servicio | No se guardó. Los servicios solo se usan en Bendey. | [Volver a intentar] |
| `PRODUCT_BRANCH_REQUIRED` | Falta la sucursal | No se guardó. El producto debe estar al menos en una sucursal. | [Volver a intentar] |
| `PRODUCT_BRANCH_UNKNOWN` | Sucursal no válida | No se guardó. Una de las sucursales elegidas no existe. Actualiza y vuelve a elegir. | [Actualizar] |
| `PRODUCT_BRANCH_FORBIDDEN` | Sucursal no permitida | No se guardó. Solo un administrador puede cambiar productos de otras sucursales. | [Hablar con el administrador] |
| `PRODUCT_BRANCH_HAS_STOCK` | Todavía tiene stock | No se guardó. El producto todavía tiene stock en la sucursal que quitaste: trasládalo o ajústalo a cero primero. | [Volver a intentar] |
| `PRODUCT_BRANCH_PENDING_TRANSFER` | Traslado pendiente | No se guardó. El producto tiene un traslado pendiente en la sucursal que quitaste: termínalo o anúlalo primero. | [Volver a intentar] |
| `PRODUCT_CODE_IN_USE_ELSEWHERE` | Ese código ya existe | No se guardó. Ese código ya lo usa un producto que no se ve aquí: muéstralo aquí o usa otro código. | [Volver a intentar] |
| `CATEGORY_APP_REQUIRED` | Elige dónde se ve | No se guardó. La categoría debe verse al menos en una aplicación. | [Volver a intentar] |
| `CATEGORY_NAME_ELSEWHERE` | Esa categoría ya existe | No se guardó. Ya existe una categoría con ese nombre en Bendey. | [Volver a intentar] |
| `CATEGORY_HAS_VISIBLE_PRODUCTS` | Tiene productos a la vista | No se guardó. Esta categoría tiene productos a la vista en esa aplicación. | [Volver a intentar] |
| `CATEGORY_PRODUCTS_ONLY_HERE` | No se puede ocultar | No se guardó. Hay productos de esta categoría que solo se ven en esa aplicación: muéstralos en la otra primero. | [Volver a intentar] |
| `BRANCH_HAS_ONLY_PRODUCTS` | Sucursal con productos | No se eliminó la sucursal. Hay productos que solo están ahí: pásalos primero a otra sucursal. | [Volver a intentar] |
| `PURCHASE_ALREADY_VOIDED` | Compra ya anulada | Esta compra ya estaba anulada. Actualiza la lista. | [Actualizar] |
| `PURCHASE_CREDIT_DUE_DATE_REQUIRED` | Falta el vencimiento | No se registró la compra. Si es a crédito, indica la fecha de vencimiento. | [Volver a intentar] |
| `PURCHASE_CREDIT_INSTALLMENTS_INVALID` | Cuotas no válidas | No se registró la compra. Las cuotas deben sumar el total y vencer después de la fecha de emisión. | [Volver a intentar] |
| `PURCHASE_DATE_FUTURE` | Fecha no válida | No se registró la compra. La fecha no puede ser posterior a hoy. | [Volver a intentar] |
| `PURCHASE_DOCUMENT_DUPLICATE` | Compra repetida | No se registró: ya tienes una compra de este proveedor con ese tipo, serie y número. | [Volver a intentar] |
| `PURCHASE_PAYMENT_CONDITION_INVALID` | Forma de pago no válida | No se registró la compra. Elige si es al contado o a crédito. | [Volver a intentar] |
| `PURCHASE_PAYMENT_METHOD_REQUIRED` | Falta el método de pago | No se registró la compra. Elige con qué método la pagaste. | [Volver a intentar] |
| `PURCHASE_SUPPLIER_INVALID` | Proveedor no válido | No se registró la compra. El proveedor no existe o está inactivo: elige otro. | [Volver a intentar] |
| `PURCHASE_SUPPLIER_REQUIRED` | Falta el proveedor | No se registró la compra. Elige el proveedor. | [Volver a intentar] |
| `PURCHASE_VOID_CASH_REQUIRED` | Abre tu caja | No se anuló la compra. Se pagó en efectivo: abre tu caja para que el dinero vuelva a ella e intenta de nuevo. | [Abrir caja] |
| `INVOICE_FINAL_CONSUMER_LIMIT` | Identifica al cliente | No se emitió la factura ni se registró un cobro. El total supera el máximo para consumidor final: elige un cliente con su cédula o RUC. | [Volver a intentar] |
| `REFUND_REISSUED_SALE` | Comprobante re-emitido | No se registró otra devolución: el dinero de este comprobante ya pasó al comprobante nuevo. | [Ver Ventas] |
| `REPORT_DOC_KIND_INVALID` | Tipo no válido | Elige boleta, factura o nota de venta para filtrar el reporte. | [Volver a intentar] |
| `REPORT_EXPORT_NOT_ALLOWED` | No incluido en tu plan | Tu plan no incluye exportar reportes. | [Ver planes] · [Hablar con el administrador] |
| `SALE_DOCTYPE_SERIES_MISMATCH` | Serie equivocada | No se emitió el comprobante: la serie elegida es de otro tipo. Elige la serie que corresponde. | [Volver a intentar] |
| `SALE_ISSUE_DATE_TOO_OLD` | Fecha fuera de plazo | No se emitió el comprobante: la fecha de emisión ya pasó el plazo permitido. Elige una más reciente. | [Volver a intentar] |
| `SALE_ISSUE_DATE_IN_FUTURE` | Fecha futura | No se emitió el comprobante: la fecha de emisión no puede ser posterior a hoy. | [Volver a intentar] |
| `SALE_ITEM_DISCOUNT_INVALID` | Descuento no válido | No se cobró. El descuento de un producto no puede ser negativo ni mayor que su importe. | [Volver a intentar] |
| `SALE_ITEM_PRICE_INVALID` | Precio no válido | No se cobró. El precio de un producto no puede ser negativo. | [Volver a intentar] |
| `SALE_ITEM_QUANTITY_INVALID` | Cantidad no válida | No se cobró. La cantidad de cada producto debe ser mayor que cero. | [Volver a intentar] |
| `SALE_PAYMENT_AMOUNT_INVALID` | Monto no válido | No se cobró. El monto de un pago no puede ser negativo. | [Volver a intentar] |
| `SALE_PAYMENT_METHOD_INVALID` | Método de pago no válido | No se cobró. El método de pago no existe o está inactivo: elige otro. | [Volver a intentar] |
| `SALE_PRODUCT_INACTIVE` | Producto inactivo | No se cobró. Uno de los productos está inactivo: quítalo o actívalo en Productos. | [Volver a intentar] |
| `SALE_PRODUCT_NOT_FOUND` | Producto no encontrado | No se cobró. Uno de los productos ya no existe: quítalo y vuelve a intentar. | [Volver a intentar] |
| `SALE_TOTAL_INVALID` | Total no válido | No se cobró. El total no puede ser negativo: revisa precios y descuentos. | [Volver a intentar] |
| `SERIES_NOT_ASSIGNED` | Serie no asignada | Esa serie no está asignada a tu usuario. Elige una de las tuyas o habla con tu administrador. | [Volver a intentar] · [Hablar con el administrador] |
| `TAX_ID_INVALID` | RUC no válido | El RUC no es válido. Revisa que tenga 13 dígitos y termine en 001. | [Volver a intentar] |
| `DELIVERY_CANCEL_REASON_REQUIRED` | Falta el motivo | Escribe el motivo de la cancelación (mínimo 3 letras) y vuelve a intentar. | [Volver a intentar] |
| `DRIVER_INACTIVE` | Repartidor dado de baja | Ese repartidor ya no está activo. Elige a otro. | [Volver a intentar] |
| `DRIVER_UNAVAILABLE` | Repartidor no disponible | Ese repartidor está marcado como no disponible. Elige a otro o espera a que se conecte. | [Volver a intentar] |
| `SESSION_ALREADY_CLOSED` | Pedido ya cerrado | Este pedido ya fue cobrado o cerrado y no se puede cancelar. Actualiza para ver el estado. | [Actualizar] |
| `SESSION_NOT_ASSIGNABLE` | No se puede asignar | Este pedido ya no se puede asignar: está cerrado, entregado o cancelado. Actualiza para ver el estado. | [Actualizar] |
| `SESSION_NOT_DELIVERY` | No es un pedido de delivery | Este pedido no es de delivery, así que no se gestiona desde Delivery. Actualiza para ver el estado. | [Actualizar] |
| `USE_DELIVERY_ASSIGNMENT` | Cambia el estado desde Delivery | Este pedido ya tiene un repartidor. Cambia su estado desde Delivery. | [Actualizar] |
| `DELIVERY_FEE_FORBIDDEN` | Sin permiso para la tarifa | No tienes permiso para cambiar la tarifa de delivery. | [Hablar con el administrador] |
| `DELIVERY_FEE_INVALID` | Tarifa no válida | Revisa la tarifa: usa un monto entre S/ 0 y S/ 999.99. | [Volver a intentar] |
| `DELIVERY_FEE_NOT_EDITABLE` | Tarifa no editable | Este pedido ya no admite cambios en la tarifa de delivery. | [Actualizar] |
| `CASH_TENDERED_TOO_LOW` | Monto no válido | El monto con el que pagas debe cubrir el total del pedido. | [Volver a intentar] |
| `COLLECTION_REQUIRED` | Falta cobrar | Primero marca «Cobrado» antes de marcar la entrega. | [Actualizar] |
| `COLLECT_NOT_APPLICABLE` | Sin pago contra entrega | Este pedido no es de pago contra entrega. | [Actualizar] |
| `COLLECT_STATUS_INVALID` | Aún no puedes cobrar | Solo puedes cobrar cuando ya recogiste el pedido. | [Actualizar] |
| `PAYMENT_MODE_NOT_AVAILABLE` | Pago no disponible | El pago contra entrega no está disponible en este restaurante. | [Hablar con el administrador] |
| `PAYMENT_NOT_EDITABLE` | Pago no editable | Este pedido ya no admite cambios en el pago. | [Actualizar] |
| `SELLER_INVALID` | Vendedor no válido | El vendedor elegido ya no está disponible. Elige otro. | [Volver a intentar] |
| `SETTLEMENT_INVALID_PAYMENTS` | Pedido ya no rendible | Algún pedido ya no se puede rendir: ya se rindió o cambió. Actualiza la lista. | [Actualizar] |
| `SETTLEMENT_MIXED_COLLECTORS` | Un solo repartidor | Una rendición es de un solo repartidor. Elige los pedidos de una sola persona. | [Volver a intentar] |
| `SETTLEMENT_NO_SERIES` | Falta la serie de Nota de Venta | No hay una serie de Nota de Venta activa en esta sucursal. Pídele al administrador que la cree en Ajustes. | [Hablar con el administrador] |
| `SETTLEMENT_NO_CASH_SESSION` | Abre tu caja | Abre tu caja para recibir el efectivo del repartidor. | [Volver a intentar] |
| `SETTLEMENT_REASON_REQUIRED` | Falta el motivo | Hay una diferencia con lo esperado: escribe el motivo (mínimo 3 letras) y vuelve a intentar. | [Volver a intentar] |
| `SETTLEMENT_AMOUNT_INVALID` | Monto no válido | Revisa el monto que recibiste: debe ser un número igual o mayor a cero. | [Volver a intentar] |
| `SETTLEMENT_TOO_MANY` | Demasiados pedidos | Puedes rendir hasta 50 pedidos a la vez. Quita algunos y vuelve a intentar. | [Volver a intentar] |
| `SETTLEMENT_PARTIAL` | Rendición incompleta | Algunos pedidos no pudieron facturarse y siguen por rendir. Los demás ya quedaron rendidos. Actualiza para ver el estado. | [Actualizar] |
| `REFUND_NOT_PENDING` | Devolución ya cerrada | Este cobro ya no está por devolver. Actualiza para ver el estado. | [Actualizar] |
| `MARKETPLACE_PAUSED` | Pedidos en pausa | El restaurante no está recibiendo pedidos por ahora. | [Volver a intentar] |
| `MARKETPLACE_PAUSE_INVALID` | Pausa no válida | La pausa debe durar entre 1 minuto y 24 horas, o ser indefinida. | [Volver a intentar] |
| `MARKETPLACE_THRESHOLD_INVALID` | Minutos no válidos | Los minutos deben estar entre 0 y 240. | [Volver a intentar] |
| `ORDER_NOT_CANCELLABLE` | No se puede cancelar | Este pedido ya está en preparación y no se puede cancelar desde la app. Actualiza para ver el estado. | [Actualizar] |
| `DOC_REQUEST_NOT_COLLECTED` | Primero marca «Cobrado» | Primero marca «Cobrado»: el comprobante se pide cuando el cliente ya pagó. | [Actualizar] |
| `DOC_REQUEST_INVALID` | Revisa los datos | Revisa los datos del comprobante: boleta con DNI de 8 dígitos o factura con RUC de 11 dígitos y razón social. | [Volver a intentar] |
| `DOC_REQUEST_EXISTS` | Ya hay una solicitud | Este pedido ya tiene una solicitud de comprobante. Actualiza para ver el estado. | [Actualizar] |
| `DOC_REQUEST_NOT_PENDING` | Solicitud ya atendida | Esta solicitud ya fue emitida o cancelada. Actualiza la lista. | [Actualizar] |
| `DOC_REQUEST_NO_SERIES` | Falta la serie | No hay una serie activa para ese comprobante en esta sucursal. Pídele al administrador que la cree en Ajustes. | [Hablar con el administrador] |
| `DOC_REQUEST_BUYER_REQUIRED` | Falta la cédula o el RUC | El total supera el máximo para consumidor final. Cancela la solicitud y pídela otra vez con la cédula o el RUC del cliente. | [Volver a intentar] |
| `DOC_REQUEST_BOLETA_LIMIT` | Falta el DNI | Una boleta de S/ 700 o más necesita el DNI del cliente. Cancela la solicitud y pídela otra vez con el DNI. | [Volver a intentar] |
| `CASH_PENDING_SETTLEMENT` | Efectivo por recibir | Tienes efectivo de delivery ya facturado que el repartidor aún no te entrega. Recíbelo en la pestaña Rendiciones de Entregas antes de cerrar la caja. | [Actualizar] |
| `PAYMENT_NOT_PENDING_REVIEW` | Pago ya atendido | Este pago ya fue validado o rechazado. Actualiza la lista. | [Actualizar] |
| `PAYMENT_REJECT_REASON_REQUIRED` | Falta el motivo | Indica por qué rechazas el pago (mínimo 3 caracteres). | [Volver a intentar] |
| `PAY_METHOD_NOT_FOUND` | Medio no encontrado | Ese medio de pago no existe. | [Actualizar] |
| `PAY_METHOD_CODE_INVALID` | Medio no válido | Elige un medio de pago que no sea efectivo de los registrados en Caja y Bancos. | [Volver a intentar] |
| `PAY_METHOD_LABEL_REQUIRED` | Falta el nombre | Escribe el nombre del medio de pago. | [Volver a intentar] |
| `PAY_METHOD_EXISTS` | Medio repetido | Ya ofreces ese medio de pago. | [Volver a intentar] |
| `MANUAL_PAYMENT_NOT_AVAILABLE` | Pago con captura no disponible | El pago con captura no está disponible en este restaurante. | [Hablar con el administrador] |
| `PAYMENT_REVIEW_MINUTES_INVALID` | Plazo no válido | El plazo para pagar debe estar entre 5 y 120 minutos. | [Volver a intentar] |
| `ORDER_PAYMENT_PENDING` | Pago por validar | Este pedido espera la validación del pago. Valídalo o recházalo en Entregas. | [Actualizar] |
| `MANUAL_PAYMENT_METHOD_INVALID` | Medio no disponible | Elige uno de los medios de pago que ofrece el restaurante. | [Volver a intentar] |
| `PAYMENT_PROOF_NOT_ALLOWED` | No admite captura | Este pedido ya no admite subir la captura del pago. | [Actualizar] |
| `PAYMENT_EXPIRED` | Plazo vencido | El tiempo para pagar venció y el pedido se canceló. | [Actualizar] |
| `PAYMENT_PROOF_TOO_MANY` | Demasiadas capturas | Subiste demasiadas capturas para este pedido. Llama al restaurante. | [Hablar con el administrador] |
| `REPORT_RANGE_INVALID` | Fechas no válidas | Revisa las fechas del reporte: usa un rango de hasta 92 días. | [Volver a intentar] |
| `DELIVERY_MIN_ORDER_NOT_REACHED` | Pedido mínimo | El pedido no llega al mínimo de delivery del restaurante. | [Volver a intentar] |
| `DELIVERY_MIN_ORDER_INVALID` | Mínimo no válido | El pedido mínimo debe estar entre S/ 0 y S/ 9999.99. | [Volver a intentar] |
| `DELIVERY_ETA_INVALID` | Tiempo no válido | El tiempo de entrega debe estar entre 0 y 240 minutos. | [Volver a intentar] |
| `DELIVERY_RULES_UNAVAILABLE` | Reglas no disponibles | Las reglas de delivery aún no están disponibles para este restaurante; intenta de nuevo en unos minutos. | [Actualizar] |
| `COMPANY_ADMIN_REQUIRED` | Solo administradores | Solo un administrador puede cambiar los datos de la empresa, las sucursales y las series. | [Hablar con el administrador] |
| `OUTSIDE_BUSINESS_HOURS` | Fuera de horario | El restaurante está cerrado por ahora. Intenta de nuevo cuando abra. | [Actualizar] |
| `BUSINESS_HOURS_INVALID` | Horario no válido | Revisa el horario: cada tramo necesita día, hora de apertura y de cierre distintas (formato HH:MM). | [Volver a intentar] |
| `BUSINESS_HOURS_UNAVAILABLE` | Horario no disponible | El horario de atención aún no está disponible para este restaurante; intenta de nuevo en unos minutos. | [Actualizar] |
| `SESSION_HAS_SERVED_ITEMS` | Platos ya servidos | Este pedido tiene platos ya servidos. Si lo anulas se borran igual: confirma para continuar. | [Volver a intentar] |
| `OVERPAYMENT_NOT_CASH` | Solo efectivo da vuelto | Solo el efectivo puede dar vuelto: el pago con Yape, tarjeta o transferencia no puede ser mayor al total. | [Volver a intentar] |
| `OVERPAYMENT_TOO_HIGH` | Vuelto muy alto | El vuelto sería demasiado alto. Revisa el monto recibido. | [Volver a intentar] |
| `DISCOUNT_FORBIDDEN` | Sin permiso de descuentos | No tienes permiso para dar descuentos ni cambiar precios. Pídele a un administrador que lo haga o que te lo autorice. | [Hablar con el administrador] |
| `OPS_CONTROLS_UNAVAILABLE` | Controles no disponibles | Los controles de operación aún no están disponibles para este restaurante; intenta de nuevo en unos minutos. | [Actualizar] |
| `REOPEN_SALE_NOT_CANCELLED` | Venta sin anular | Primero anula la venta; después podrás reabrir el pedido para cobrarlo de nuevo. | [Actualizar] |
| `REOPEN_NOT_APPLICABLE` | No se puede reabrir | Esta venta no viene de una mesa o pedido del restaurante, o ya fue reemplazada por otro comprobante. | [Actualizar] |
| `REOPEN_TABLE_OCCUPIED` | Mesa ocupada | La mesa ya tiene otro pedido abierto. Libérala antes de reabrir este. | [Actualizar] |
| `REOPEN_TOO_OLD` | Pedido muy antiguo | Pasaron más de 48 horas desde que se cerró este pedido y ya no se puede reabrir. | [Actualizar] |
| `REOPEN_REASON_REQUIRED` | Falta el motivo | Indica el motivo para reabrir el pedido (mínimo 3 caracteres). | [Volver a intentar] |
| `COUNT_EMPTY` | Conteo vacío | Cuenta al menos un producto. | [Volver a intentar] |
| `COUNT_TOO_MANY` | Demasiados productos | Un conteo admite hasta 500 productos a la vez. | [Volver a intentar] |
| `COUNT_INVALID` | Cantidades inválidas | Revisa las cantidades contadas: no pueden ser negativas ni vacías. | [Volver a intentar] |
| `RC_SHARE_UNAVAILABLE` | Reparto no disponible | El reparto del recargo al consumo aún no está disponible para este restaurante; intenta de nuevo en unos minutos. | [Actualizar] |
| `RC_SHARE_PERIOD_INVALID` | Período no válido | Elige un período válido (de hasta 92 días, sin fechas futuras). | [Volver a intentar] |
| `RC_SHARE_LINES_INVALID` | Montos del reparto | Indica cuánto recibe cada trabajador (montos mayores a cero y sin repetir personas). | [Volver a intentar] |
| `RC_SHARE_EXCEEDS_PENDING` | Reparto excedido | El reparto supera lo que queda por repartir de ese período. | [Actualizar] |
| `RC_SHARE_NO_CASH_SESSION` | Caja cerrada | Abre tu caja para pagar el reparto en efectivo. | [Volver a intentar] |
| `RC_SHARE_NOTHING` | Nada por repartir | En ese período no hay recargo al consumo por repartir. | [Actualizar] |
| `TIP_AMOUNT_INVALID` | Propina no válida | La propina debe ser mayor a S/ 0 y no pasar de S/ 5000. | [Volver a intentar] |
| `TIPS_UNAVAILABLE` | Propinas no disponibles | Las propinas aún no están disponibles para este restaurante; intenta de nuevo en unos minutos. | [Actualizar] |
| `TIP_NOTHING_TO_PAY` | Sin propinas por pagar | Este mozo no tiene propinas por pagar. | [Actualizar] |
| `TIP_NO_CASH_SESSION` | Caja cerrada | Abre tu caja para pagar las propinas. | [Volver a intentar] |
| `TIP_STAFF_REQUIRED` | Falta el mozo | Indica a qué mozo pagas las propinas. | [Volver a intentar] |
| `EARNINGS_UNAVAILABLE` | Ganancias no disponibles | Las ganancias de repartidores aún no están disponibles para este restaurante; intenta de nuevo en unos minutos. | [Actualizar] |
| `EARNINGS_NOTHING_TO_PAY` | Sin ganancias por pagar | Este repartidor no tiene ganancias por pagar. | [Actualizar] |
| `EARNINGS_NO_CASH_SESSION` | Caja cerrada | Abre tu caja para pagar las ganancias del repartidor. | [Volver a intentar] |
| `EARNINGS_DRIVER_REQUIRED` | Falta el repartidor | Indica a qué repartidor pagas. | [Volver a intentar] |
| `DELIVERY_ZONE_CODE_INVALID` | Distrito no válido | El distrito debe ser un código de ubigeo de 6 dígitos. | [Volver a intentar] |
| `DELIVERY_ZONE_NAME_REQUIRED` | Falta el nombre de la zona | Escribe el nombre de la zona. | [Volver a intentar] |
| `DELIVERY_ZONE_VALUE_INVALID` | Datos de la zona no válidos | Revisa la tarifa y el pedido mínimo (entre S/ 0 y S/ 999.99) y el tiempo (0 a 240 minutos). | [Volver a intentar] |
| `DELIVERY_ZONE_NOT_FOUND` | Zona no encontrada | Esa zona no existe. | [Actualizar] |
| `DELIVERY_ZONES_UNAVAILABLE` | Zonas no disponibles | Las zonas de reparto aún no están disponibles para este restaurante; intenta de nuevo en unos minutos. | [Actualizar] |
| `OUT_OF_DELIVERY_ZONE` | Fuera de la zona de reparto | Este restaurante no reparte en tu zona. Puedes recoger tu pedido en el local o elegir otro restaurante. | [Volver a intentar] |
| `DELIVERY_ADDRESS_NEEDS_DISTRICT` | Falta el distrito | Edita tu dirección y elige el distrito para saber si este restaurante te reparte. | [Volver a intentar] |
| `SUMMARY_VOID_*` | No se pudo anular en SUNAT | No se pudo anular el comprobante en SUNAT. Revisa su estado en Ventas antes de volver a intentar. | [Ver Ventas] · [Contactar a soporte] |

`PIN_LOCKED`: si el servidor trae `espera N minuto(s)`, el mensaje pasa a "Demasiados intentos. Espera N minutos o pídele al administrador que restablezca el PIN." ("minuto" si N = 1).

## Reserva por clase de fallo y flujo (code desconocido o ausente)

### Sin conexión (la petición NO salió)

| flujo | mensaje | acciones |
|---|---|---|
| Genérico (lecturas, listas, ajustes) (`GENERIC`) | No hay conexión con el servidor. Revisa tu internet y vuelve a intentar. | [Reintentar] |
| Enviar comanda (`SEND_COMANDA`) | No se pudo enviar el pedido. No salió a cocina. Revisa tu conexión y vuelve a intentar. | [Reintentar] · [Mantener pedido en pantalla] |
| Cobrar (`CHARGE`) | No hay conexión con el servidor y no se registró el cobro. Revisa tu conexión y vuelve a intentar. | [Reintentar] |
| Abrir mesa (`OPEN_TABLE`) | No se pudo abrir la mesa porque no hay conexión. Intenta de nuevo. | [Reintentar] |
| Anular / devolver (`VOID_REFUND`) | No hay conexión con el servidor. No se anuló ni se devolvió nada. Revisa tu conexión y vuelve a intentar. | [Reintentar] |
| Caja (abrir / cerrar / mover) (`CASH`) | No hay conexión con el servidor y la operación de caja no se realizó. Tus ventas siguen guardadas. Revisa tu conexión y vuelve a intentar. | [Reintentar] |
| Login por PIN (`LOGIN_PIN`) | No hay conexión con el servidor. Revisa tu internet. | [Reintentar] |
| Login por correo (`LOGIN_EMAIL`) | No hay conexión con el servidor. Revisa tu internet. | [Reintentar] |

### Timeout o corte (pudo ejecutarse)

| flujo | mensaje | acciones |
|---|---|---|
| Genérico (lecturas, listas, ajustes) (`GENERIC`) | El servidor tardó demasiado en responder. Revisa tu conexión y vuelve a intentar. | [Reintentar] |
| Enviar comanda (`SEND_COMANDA`) | No pudimos confirmar el envío del pedido. Puede que sí haya llegado a cocina: revisa la mesa antes de volver a enviarlo para no duplicarlo. | [Actualizar] · [Reintentar] |
| Cobrar (`CHARGE`) | No pudimos confirmar el cobro. Antes de intentar de nuevo, revisa en Ventas si ya se registró para no cobrar dos veces. | [Ver Ventas] · [Reintentar] |
| Abrir mesa (`OPEN_TABLE`) | No pudimos confirmar si la mesa se abrió. Actualiza las mesas y vuelve a intentar. | [Actualizar] · [Reintentar] |
| Anular / devolver (`VOID_REFUND`) | No pudimos confirmar la operación. Antes de volver a intentar, revisa en Ventas si ya quedó registrada. | [Ver Ventas] · [Reintentar] |
| Caja (abrir / cerrar / mover) (`CASH`) | No pudimos confirmar la operación de caja. Actualiza tu caja para ver si se registró antes de reintentar. Tus ventas siguen guardadas. | [Actualizar] · [Reintentar] |
| Login por PIN (`LOGIN_PIN`) | El servidor tardó demasiado en responder. Revisa tu internet y vuelve a intentar. | [Reintentar] |
| Login por correo (`LOGIN_EMAIL`) | El servidor tardó demasiado en responder. Revisa tu internet y vuelve a intentar. | [Reintentar] |

### 5xx (el servidor falló; NO es falta de red)

| flujo | mensaje | acciones |
|---|---|---|
| Genérico (lecturas, listas, ajustes) (`GENERIC`) | Tuvimos un problema de nuestro lado. No se perdió nada de lo que ya cobraste. Vuelve a intentar en unos minutos. | [Reintentar] |
| Enviar comanda (`SEND_COMANDA`) | Tuvimos un problema de nuestro lado y no pudimos confirmar el pedido. Revisa la mesa antes de volver a enviarlo para no duplicarlo. | [Actualizar] · [Reintentar] |
| Cobrar (`CHARGE`) | Tuvimos un problema de nuestro lado y no pudimos confirmar el cobro. Antes de intentar de nuevo, revisa en Ventas si ya se registró. | [Ver Ventas] · [Reintentar] |
| Abrir mesa (`OPEN_TABLE`) | Tuvimos un problema de nuestro lado. Actualiza las mesas y vuelve a intentar. | [Actualizar] · [Reintentar] |
| Anular / devolver (`VOID_REFUND`) | Tuvimos un problema de nuestro lado y no pudimos confirmar la operación. Revisa en Ventas si ya quedó registrada antes de volver a intentar. | [Ver Ventas] · [Reintentar] |
| Caja (abrir / cerrar / mover) (`CASH`) | Tuvimos un problema de nuestro lado. Tus ventas siguen guardadas. Actualiza tu caja y vuelve a intentar en unos minutos. | [Actualizar] · [Reintentar] |
| Login por PIN (`LOGIN_PIN`) | Tuvimos un problema de nuestro lado. Vuelve a intentar en unos minutos. | [Reintentar] |
| Login por correo (`LOGIN_EMAIL`) | Tuvimos un problema de nuestro lado. Vuelve a intentar en unos minutos. | [Reintentar] |

### Respuesta ilegible (HTML de proxy en un 2xx, JSON roto)

| flujo | mensaje | acciones |
|---|---|---|
| Cobrar (`CHARGE`) | No pudimos leer la respuesta del servidor. Antes de intentar de nuevo, revisa en Ventas si el cobro ya se registró. | [Ver Ventas] · [Reintentar] |
| Enviar comanda (`SEND_COMANDA`) | No pudimos leer la respuesta del servidor. Revisa la mesa antes de volver a enviar el pedido para no duplicarlo. | [Actualizar] · [Reintentar] |
| Genérico (lecturas, listas, ajustes) (`GENERIC`) | No pudimos leer la respuesta del servidor. Vuelve a intentar; si sigue igual, avisa a soporte. | [Reintentar] · [Contactar a soporte] |

### Otros fallos

| caso | mensaje | acciones |
|---|---|---|
| TLS / certificado | No se pudo establecer una conexión segura con el servidor. Revisa la fecha y la hora de tu equipo y tu red, y vuelve a intentar. | [Reintentar] |
| Otro fallo (cobrar, `CHARGE`) | No se pudo completar el cobro. Antes de intentar de nuevo, revisa en Ventas si ya se registró. | [Ver Ventas] · [Reintentar] |
| Otro fallo (enviar comanda, `SEND_COMANDA`) | No se pudo enviar el pedido. Revisa la mesa antes de volver a enviarlo. Vuelve a intentar; si sigue igual, avisa a soporte. | [Actualizar] · [Reintentar] |
| Otro fallo (resto de flujos) | No se pudo completar la operación. Vuelve a intentar; si sigue igual, avisa a soporte. | [Reintentar] · [Contactar a soporte] |
| HTTP 401 sin code, fuera de login (sesión) | Tu sesión venció. Vuelve a iniciar sesión para continuar. | [Iniciar sesión] |
| HTTP 401 sin code, login por PIN | PIN incorrecto. Vuelve a intentar o cambia de estación. | [Volver a intentar] · [Cambiar estación] |
| HTTP 401 sin code, login por correo | Correo o contraseña incorrectos. Revisa tus datos y vuelve a intentar. | [Volver a intentar] |
| HTTP 402 (suscripción) | Tu restaurante tiene el servicio suspendido. Avisa al administrador. | [Hablar con el administrador] |
| HTTP 403 sin texto legible | No tienes permiso para hacer esto. Pídele acceso a tu administrador. | [Hablar con el administrador] |
| HTTP 404 sin texto legible | No encontramos lo que buscabas. Actualiza e intenta de nuevo. | [Actualizar] |
| HTTP 409 sin texto legible | Otra persona cambió esto al mismo tiempo. Actualiza y vuelve a intentar. | [Actualizar] |
| HTTP 429 | Demasiados intentos seguidos. Espera un momento y vuelve a intentar. | [Volver a intentar] |
| HTTP 4xx desconocido sin texto legible | No se pudo completar la operación. Vuelve a intentar; si sigue igual, avisa a soporte. | [Reintentar] · [Contactar a soporte] |

Textos fijos de login que no vienen del catálogo (validación local): "Ingresa al menos 4 dígitos", "Escribe tu correo y tu contraseña.", "Tu usuario no tiene permisos operativos".

