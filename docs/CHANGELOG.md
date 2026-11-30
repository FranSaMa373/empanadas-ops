# Changelog

Registro de cada feature o cambio relevante: qué decisiones se tomaron, por qué y qué se implementó.
Las entradas más nuevas van arriba.

---

## [0.2.0-alpha.1] - 2026-11-30

Cierra R1: la cocina en tiempo real, el uso sin conexión y un deploy gratis para la etapa de prueba.

### Qué trae

- **Tablero en vivo:** el kanban, Comandas y la cola de impresión se actualizan solos cuando otra pestaña o equipo cambia un pedido (SSE en `GET /api/pedidos/eventos`, módulo `tablero`). Con la conexión en vivo arriba, el chequeo periódico baja a cada 30 segundos.
- **Sonido:** suena al entrar un pedido tomado en otra pestaña o equipo y antes de la hora de retiro (15 minutos por defecto, se cambia por equipo en Configuración › Pedidos; un pedido tomado dentro de esa ventana no avisa). Se puede silenciar y pide "Activar sonido" hasta el primer toque.
- **Sin conexión:** se sigue viendo lo cargado y se puede pasar de una pestaña a otra, con el aviso "Sin conexión, datos de HH:MM"; la app abre aunque se recargue sin internet. Lo único que se puede hacer es mover pedidos de estado: quedan como "N cambios por enviar" y se mandan en orden al volver (con la misma clave de idempotencia si se reintenta). Pasar un pedido a En preparación por primera vez imprime la comanda y necesita conexión.

### Deploy

- **Deploy gratis (etapa de prueba):** frontend en Vercel (reenvía `/api` al backend, así el navegador ve un solo origen), backend en Render gratis (Docker, `render.yaml`, JVM ajustada a 512 MB) y Postgres en Neon. El arranque en frío tarda unos minutos. Guía en [deploy.md](deploy.md); el VPS con Docker Compose y Caddy sigue disponible para después.
- **Versión** `0.2.0-alpha.1` en el `pom.xml` y el `package.json`.

---

## [0.1.0-alpha.1] - 2026-11-26

Primer release alpha, para empezar a probarlo en el local con el sistema en internet. Junta todo lo de R1 que está en las entradas de abajo, más lo necesario para publicarlo.

### Qué trae

- **Operación:** insumos con unidades y conversiones, compras, productos con receta y costo por empanada, y stock de insumos y empanadas como libro de movimientos.
- **Catálogo:** tarifas, combos (que pueden limitarse a algunos días de la semana), márgenes y cotizador con el combo más barato aplicado solo.
- **Finanzas:** costos fijos con historial, punto de equilibrio y cierre de caja por día.
- **Pedidos:** Tomar pedido igual a la comanda de papel, comanda impresa de 80 mm con cola de impresión, tablero kanban de Comandas (arrastrar entre columnas, volver un estado atrás) y horario de la semana en tramos cada 5 minutos.
- **Rediseño dirección B:** shell claro, un solo estilo de acciones por fila y diálogos de detalle y edición más livianos en todas las pantallas.

### Para publicarlo

- **Perfil `prod`** (`SPRING_PROFILES_ACTIVE=prod`): cookie `Secure`, Swagger y OpenAPI apagados, actuator solo `/actuator/health`, `Cache-Control: no-store` en `/api` y la IP del cliente desde el `X-Forwarded-For` del proxy. Sin perfil, el desarrollo queda como antes.
- **Límite de login:** 5 intentos fallidos por IP cada 15 minutos; después 429 con `Retry-After`.
- **Deploy en un VPS** con Docker Compose y Caddy (HTTPS automático, `/api` en el mismo origen), Postgres sin puerto público y backups diarios con `pg_dump`. Guía en [deploy.md](deploy.md).
- **Versión** `0.1.0-alpha.1` en el `pom.xml` y el `package.json`.

---

## 2026-11-21 — Horario de la semana con intervalos y sección Finanzas

Para el dueño: en **Configuración > Negocio** el horario ahora se carga **por día y en tramos**, por ejemplo el martes de 12:00 a 14:00 y de 19:00 a 22:00. Cada día muestra sus horarios con un "+" para agregar otro y un tacho para quitarlo; un día sin horarios queda **Cerrado** (solo se toma por Mostrador). Abajo se ve "Abre N días por semana" y un solo **Guardar** guarda la semana entera. En Tomar pedido, la lista de horas de retiro sale de los tramos de hoy. El campo "Días que abre" desaparece: **se calcula solo** con los días que tienen horario, y Equilibrio lo usa. **Cierre de caja** y **Equilibrio** se juntan en una entrada nueva del menú, **Finanzas**, con dos pestañas; las direcciones viejas siguen funcionando.

### Decisiones

- **Horario por día y en intervalos** (S15, L17): "se deberia poder configurar la jornada por dia e incluso en intervalos, martes de 12 a 14 y de 19 a 22 por ejemplo". Reemplaza la apertura y el cierre únicos de P1.
- **Días que abre derivados** (L17): "Sí, se calculan solos (Recomendado)": los días con al menos un horario.
- **Finanzas con pestañas** (S14, L17): "equilibrio por otro lado tendria que estar en una pestaña con cierre de caja que sea como finanza o algo asi" → "Entrada Finanzas con pestañas (Recomendado)".
- **Migración (agente):** el valor viejo `finanzas.dias_abiertos` decía cuántos días pero no cuáles, así que no alcanza para elegirlos. V20 carga **los 7 días** con la apertura y el cierre que había (19:00–23:00 si nunca se cargaron): **el dueño tiene que cerrar los días que no abre**. Hasta entonces Equilibrio divide por 7 (antes, 6 por defecto).
- **Extremos incluidos (agente):** se puede retirar justo al final de un tramo (14:00 en 12:00–14:00), igual que antes se podía a la hora del cierre. Dos tramos pueden tocarse (12:00–14:00 y 14:00–16:00) pero no superponerse.
- **Dependencia entre módulos (agente):** `finanzas` lee los días que abre por el puerto público `DiasDeAtencion` de `pedidos`. `pedidos` no depende de `finanzas`, así que no hay ciclo; el horario queda en el módulo que lo usa para los turnos.
- Toda la semana cerrada: Equilibrio muestra solo la cifra por semana (no hay días por los que dividir).

### Implementado

- **Backend:** V20 crea `jornada_intervalo (dia 1–7, desde, hasta)` con sus CHECK, migra la apertura/cierre y borra de `configuracion` las claves `pedidos.apertura`, `pedidos.cierre` y `finanzas.dias_abiertos`. Dominio `JornadaSemanal` (valida 15 minutos, desde < hasta, superposición, los 7 días una vez cada uno; turnos de hoy después de ahora; chequeo del retiro: "A esa hora no se toman pedidos: hoy se atiende de 12:00 a 14:00 y de 19:00 a 22:00"). `GET/PUT /api/pedidos/configuracion` pasan a `{dias:[{dia, intervalos:[{desde, hasta}]}], diasQueAbre}` (solo el dueño); `GET /api/pedidos/toma` cambia `apertura`/`cierre` por `jornada` (los tramos de hoy). Se quitaron `GET/PUT /api/finanzas/configuracion`; `EscenarioEquilibrio.docenasDia` puede ser `null` (0 días).
- **Frontend:** editor semanal en Configuración > Negocio; entrada **Finanzas** en Gestión (`/finanzas/cierre`, `/finanzas/equilibrio`; `/finanzas`, `/pedidos/cierre`, `/equilibrio` y `/costos-fijos/equilibrio` redirigen conservando la query); Equilibrio muestra "Días que abre: N (según la jornada)" con el enlace a Configuración > Negocio; la ayuda de la hora de retiro agrupa los tramos. `schema.d.ts` regenerado.
- **Tests:** dominio `JornadaSemanalTest` (9), API `JornadaApiTest` (7), equilibrio con los días derivados en `FinanzasApiTest` y `CalculadoraEquilibrioTest`; se adaptaron `PedidosApiTest` y `PedidoHorarioTest`.

---

## 2026-11-21 — Pedidos, comanda impresa, Comandas y cierre de caja

Para el dueño: un grupo nuevo del menú, **Atención**, para el mostrador. **Tomar pedido** es la comanda de papel en pantalla: los gustos en dos columnas con un contador de Horno (con redondel) y uno de Frita por gusto, lo que hay de cada uno, la hora de retiro o Mostrador, nombre y teléfono opcionales, el número del día y el total con el combo más barato ya aplicado. "Imprimir comanda" saca las dos copias de 80 mm (local y cocina) por la impresora térmica; al imprimirse, el pedido pasa a En preparación y sus empanadas salen del stock. **Comandas** muestra los pedidos de la noche, primero los que hay que entregar antes, con Listo, Retirado, Cobrar (Mercado Pago o efectivo), Reimprimir y Cancelar. **Cierre de caja** (solo el dueño) dice cuánto tendría que haber en Mercado Pago y en efectivo; se carga lo contado y queda guardada la diferencia. En Productos, cada gusto tiene su **nombre corto** para la comanda y el botón **Orden en la comanda** elige en qué orden se imprimen.

### Decisiones

Del relevamiento y el prototipo (`odd/tasks/pedidos-comanda.md`, artboards `design/toma-de-pedido/05` y `06`):

- **El sistema imprime la comanda**, para no escribir dos veces: "si quieren seguir usando las comandas escritas implicaria escritura en la pagina y despues escribir a mano la comanda".
- **La pantalla y la comanda copian la de papel** ("la idea es mantener lo que ya conocen"): dos columnas de gustos con columnas H y F; el mismo gusto puede ir al horno y frito en un pedido ("si piden una de pollo frita y una de pollo al horno"); **el redondel es horno** ("ah no para entonces esta bien el redondel es horno me confundi yo"). Sin "Surtida sugerida" ("no le veo el sentido").
- **Combos automáticos** ("Automático (Recomendado)"): "si un cliente te compra 2 docenas sin lomo y hay una oferta que lo abarca deberias tomarla". Se puede quitar.
- **Nombre opcional y número de pedido:** "si llaman o mostrador lo dejamos como opcional pero con un numero de pedido que se genere por si hay problemas". Se paga al retirar.
- **Gustos configurables:** "deberia ser configurable, si tenes mas productos, hay mas productos en la comanda" (orden y nombre corto).
- **Horario configurable, a medias:** "el usuario tiene que poder configurar las horas de jornada. Pero dejalo como un pendiente." Se hizo lo mínimo: apertura y cierre, 19:00–23:00 mientras no se cargue nada.
- **Pantalla validada:** "No importa me parece que mas accesible que esto imposible, avancemos a la implementacion". La hora actual a la vista y solo horas futuras en la lista: "una hora anterior no es ni opcion".

De la implementación (`odd/tasks/pedidos.md`):

- **Stock: descuenta y deja pasarse:** "si avanzaron igual es porque o el stock estaba desactualizado o la hacen en el momento por lo que tecnicamente se aumenta el stock". El faltante se registra como producción que gasta insumos, "pero no es bloqueante"; pasarse "es solo en el modo manual, el bot en el futuro va a tener que preguntar".
- **Estados:** "Tomado, en preparacion ( el estado natural cuando se imprime la comanda), en camino (todavia no sirve) , para retirar (listo en mostrador) , retirado. Y un estado aparte es pagado, sin pagar." Se cobra con Mercado Pago o efectivo.
- **Pantalla Comandas:** "todas las comandas de esa noche mostrando primero las mas recientes a retirar. Doble pantalla dudo que haya por ahora."
- **Impresión desde el navegador, preparada para imprimirse sola:** "con el bot la comanda se armaria en el sistema y se tendria que imprimir directamente, entonces la gente de la cocina sabe que se armo un pedido porque sale la comanda"; "La idea es que si se imprima sola". Por eso es una cola de impresión.
- **Cierre de caja simple** ("Sí, simple (Recomendado)").
- **Valores por defecto del agente, a confirmar en la revisión:**
  - D1: el número de pedido vuelve a 1 cada día de negocio (America/Argentina/Buenos_Aires). Una noche que pasa la medianoche no se maneja todavía.
  - D2: Cancelado existe para errores (dueño y empleados); cancelar un pedido ya impreso devuelve sus empanadas al stock (la producción automática del faltante no se deshace).
  - D3: precios, combos y totales se congelan en el pedido al crearlo.
  - D4: la búsqueda del combo más barato es una función pura de `catalogo`, expuesta por un puerto público; "Quitar combo" guarda el pedido por unidad.
  - D5: los empleados toman pedidos, usan Comandas y cobran; solo el dueño ve el cierre de caja y cambia el horario.
  - D6: el nombre corto tiene hasta 12 caracteres (tiene que entrar en la grilla de 80 mm).
  - Del backend (L6): Retirado se acepta desde En preparación o Para retirar (**corregido por el dueño, L16:** "No: primero Listo, después Retirado"; Retirado solo sale de Para retirar); Listo o Retirado antes de imprimir es 409; repetir una transición es 409, salvo "marcar impreso" (no hace nada y devuelve los avisos guardados); un pedido cobrado no se cancela ("primero anulá el cobro", con el nuevo Anular cobro); cerrada la caja de un día, sus cobros no se mueven (409); se pueden cerrar días anteriores y un día futuro es 400; los pedidos no llevan `version` (cada transición bloquea la fila); las líneas 0/0 se ignoran y el mismo producto repetido se suma; los horarios de retiro son cada 15 minutos, estrictamente después de ahora y hasta el cierre (corregido por el dueño, L12: tampoco antes de la apertura); orden de la noche: activos por hora debida (la de retiro, o la de toma si es Mostrador), después retirados y al final cancelados; la cola de impresión son los pedidos Tomado de hoy con la grilla entera; `GET /api/pedidos/toma` les da a los empleados los productos, la hora del servidor, los horarios y el stock de cada gusto (`/api/productos` y `/api/stock` siguen siendo del dueño).

### Implementado

- **V16 (productos):** `nombre_corto` (1 a 12 caracteres; nulo = la comanda usa el nombre) y `orden_comanda` (desde 1; los existentes quedan por nombre, los activos primero; los nuevos van al final). El alta y la edición aceptan el nombre corto; `GET` / `PUT /api/productos/orden-comanda` (todos los activos una vez, o 400 y no cambia nada). Puerto público nuevo `RecetasProductos.productosDeComanda()` (`ProductoDeComanda`).
- **Precio más barato (catalogo):** `CalculadoraCombos`, función pura de programación dinámica exacta sobre cuántas empanadas quedan de cada tarifa: cualquier cantidad de combos activos (el mismo puede repetirse), respetando las tarifas que admite cada uno, más el resto por unidad. Desempate: menor total, menos combos, ids menores. Un pedido demasiado grande para la búsqueda se cobra por unidad y lo dice (`limiteSuperado`). Puerto público `PreciosPedidos.precioDe(cantidades, usarCombos)` (`PrecioOptimo`, `ComboAplicado`). `POST /api/catalogo/cotizacion` sin combo elegido ahora aplica el más barato (`combos`, `limiteSuperado`) y la pestaña Cotizar muestra el combo y el ahorro.
- **V17 (stock de pedidos):** `pedido_id` en `movimiento_stock` y tres orígenes: `PEDIDO` (egreso de las empanadas al imprimir, motivo "Pedido N° 37"), `PRODUCCION_PEDIDO` (ingreso del faltante, que gasta los insumos de la receta como "Usar insumos actuales" pero nunca bloquea: el insumo queda en 0 y se avisa; un gusto sin receta entra sin insumos, también con aviso) y `CANCELACION_PEDIDO` (devuelve lo que se llevó el pedido). Idempotente por pedido: el índice único `(pedido_id, tipo_item, item_id, origen)` impide mover dos veces. Puerto público `StockDePedidos` (`descontarPedido`, `devolverPedido`, `saldosDeProductos`); `stock` deja de ser un módulo del que nadie depende. Movimientos nombra los orígenes "Pedido", "Producción por pedido" y "Cancelación de pedido".
- **V18 / V19 (módulo `pedidos`):** `pedido_numero_dia` (el número del día, tomado con `INSERT … ON CONFLICT DO UPDATE … RETURNING`: dos pedidos a la vez nunca comparten número), `pedido` (estado, pago y medio, retiro o Mostrador, nombre y teléfono opcionales, totales congelados, avisos de stock), `pedido_linea` (horno y frita por producto, con nombre, nombre corto y precio congelados), `pedido_combo` y `cierre_caja` (esperado, contado y diferencia por medio; un cierre por día). `allowedDependencies = {"shared", "usuarios", "productos", "catalogo", "stock"}`.
- **Estados:** Tomado → En preparación (al marcarse impreso: sale el stock) → Para retirar → Retirado; Cancelado (devuelve el stock si ya había salido). En camino existe en el modelo pero no se ofrece. El pago va aparte: Sin pagar / Pagado, con Mercado Pago o efectivo, y el cobro se puede anular.
- **Horario:** apertura y cierre en la tabla `configuracion` (`pedidos.apertura`, `pedidos.cierre`, en horas cada 15 minutos; sin filas, 19:00–23:00).
- **API `/api/pedidos`:** `GET /toma`, `POST /cotizacion` (no guarda), `POST` (crea en Tomado), `GET` (la noche), `GET /{id}`, `GET /cola-impresion`, `GET /{id}/comanda`, `POST /{id}/impreso`, `/listo`, `/retirado`, `/cobrar`, `/anular-cobro` y `/cancelar`; solo el dueño: `GET` / `PUT /configuracion` y `GET` / `POST /cierre` (`fecha` opcional, hoy por defecto). Los `POST` que cambian algo llevan `Idempotency-Key`.
- **Tests:** `PedidoTest`, `PedidoHorarioTest` y `CierreCajaTest` (dominio), `PedidosApiTest` y `CierreCajaApiTest` (HTTP, con un reloj de prueba), `CalculadoraCombosTest`, `StockDePedidosTest` y casos nuevos en `ProductosApiTest`, `ProductoTest`, `CatalogoApiTest` y `StockTest`.
- **Frontend:** grupo **Atención** antes de Gestión, con **Tomar pedido** (`/pedidos/nuevo`, artboard 05: botones de 48–56 px, stock informativo por gusto, "Cantidad empanadas: N", "Hora:" del servidor, Mostrador o la lista de horarios, el combo aplicado con "Quitar combo"; no imprime sin hora o Mostrador ni sin al menos una empanada), **Comandas** (`/pedidos`, tarjetas que se actualizan cada 10 s) y **Cierre de caja** (`/pedidos/cierre`, solo el dueño, con selector de fecha). En Productos, el campo "Nombre corto (comanda)" y el diálogo "Orden en la comanda". `schema.d.ts` regenerado.
- **Comanda impresa:** dos copias de 80 mm (local y cocina, cada una en su página para que la térmica corte entre ellas) impresas con `window.print()` desde un área que solo existe al imprimir. Con Chrome abierto con `--kiosk-printing` sale directo a la impresora predeterminada, sin diálogo.
- **Cola de impresión:** mientras Tomar pedido o Comandas están abiertas, cada ~5 s se imprimen solos los pedidos Tomado de hoy y se marcan impresos, de a uno. Un pedido no se imprime dos veces en la misma sesión; si el papel salió pero el servidor no confirmó, se reintenta la marca sin reimprimir.

### Correcciones tras la revisión independiente

- **Cola de impresión:** solo se reintenta marcar impreso cuando falla la red o el servidor (5xx). Si el pedido ya no estaba para imprimir (409 o 404, por ejemplo se canceló), se deja de reintentar y aparece un solo aviso: "La comanda N° X salió impresa, pero el pedido ya no estaba para imprimir: …". Nunca se reimprime.
- **Cierre de caja:** "Cerrar caja" abre una confirmación (el cierre es definitivo) con los pedidos sin cobrar y lo esperado contra lo contado; un test fija la regla actual (cerrada la caja, un pedido del día se puede cancelar pero no cobrar). Sin el punto doble en "La cerró … p. m.".
- **Horario de la jornada:** diálogo del dueño en Comandas (apertura y cierre cada 15 minutos; los errores del backend se muestran tal cual).
- **Comanda impresa:** un gusto sin nombre corto ya no se mete en la celda H (dos renglones como máximo, con "…", y letra más chica). Tomar pedido avisa cuando el pedido es demasiado grande para buscar combos.
- **Archivos de menos de 300 líneas (refactor sin cambios de comportamiento ni de API):** `PedidosService` se parte en `ConsultaPedidos` (lectura), `ColaImpresionService` (cola, comanda y marcar impreso) y `PedidosVistas`; `Pedido` en `ValidacionPedido`; `CatalogoService` en `PreciosCatalogoService` (márgenes, cotización y precio óptimo) y `TarifasDeProductos`; `CalculadoraCombos` en `BusquedaCombos` (la programación dinámica).

### Pendiente

- **Dos PC de mostrador con la cola abierta imprimirían la misma comanda:** el backend no tiene un "reclamo" del pedido en cola. Por ahora, una sola PC con Tomar pedido o Comandas abierta.
- `window.print()` no sabe si el diálogo se canceló: sin `--kiosk-printing`, cancelar la impresión igual marca el pedido como impreso (se reimprime desde Comandas).
- Una noche que pasa la medianoche (D1): hoy el número y los pedidos de la noche son del día calendario.
- El bot y los pedidos que lleguen por WhatsApp tendrán que preguntar antes de pasarse del stock (y, al principio, pedir permiso para aceptar la comanda).
- El diseño completo de la jornada (P1). Por ahora solo apertura y cierre, desde Comandas → "Horario de la jornada" (dueño).
- Después del cierre no se pueden cobrar pedidos de ese día: decidir si se permite reabrir la caja o cobrar fuera del cierre
- En camino no se usa: queda para cuando haya delivery.
- De esta entrega: la verificación completa en el navegador (tomar → imprimir → comandas → listo → cobrar → retirado → cierre) y la revisión independiente.

### Correcciones del dueño (L9, L10)

- **Configuración** al pie del menú lateral (solo el dueño, también en el menú del teléfono), con dos pestañas: **Negocio** (los días que abre por semana, antes en Equilibrio, y el horario de la jornada, antes un diálogo en Comandas, cada uno con su botón Guardar) y **Costos fijos** (la lista entera, ahora en `/configuracion/costos-fijos`). **Equilibrio** queda en Gestión como entrada propia (`/equilibrio`) y muestra los días sin editarlos, con "Cambiar en Configuración". Las direcciones viejas `/costos-fijos…` redirigen a las nuevas.
- **Pedidos** reemplaza a Comandas (misma pantalla, mismas acciones y cola de impresión) y sale del menú "Tomar pedido": el botón **Tomar pedido** de Pedidos abre la comanda en un diálogo grande, casi a pantalla completa, armada igual que el artboard 05 ("El espacio: el menú lateral la achica"); entra en 1366×768 sin desplazarse con 12 gustos. Después de imprimir queda abierto y vacío para el siguiente; cerrarlo con algo anotado pide confirmación.

### Correcciones del dueño (L12, L13, L14)

- **Tomar pedido en dos pasos** ("para que haya menos informacion en pantalla y sea mas claro"): **Paso 1 de 2 · Gustos** tiene la grilla (Horno con redondel y Frita por fila, lo que hay de cada gusto), "Cantidad empanadas: N" con al horno y fritas, el total en vivo con el combo ("Se aplicó … ahorra $ X", "Por unidad saldría $ Y", "Quitar combo") y **Siguiente**, que espera al menos una empanada. **Paso 2 de 2 · Retiro y cliente** tiene "Hora:" del servidor, "¿A qué hora retira?" (Mostrador / ahora o la lista, obligatorio), Nombre y Teléfono (opcionales), un resumen del paso 1 (cantidad, total y combo), **Volver** (no se pierde nada) e **Imprimir comanda**, que espera la hora o Mostrador. Después de imprimir vuelve al paso 1, vacío. Ctrl+P imprime solo desde el paso 2 y cuando se puede.
- **Los gustos ya no se pisan con lo de abajo** ("los gustos ya al ser 9 se descolocan"): la grilla, en dos columnas de la mitad de filas cada una, ocupa el alto que queda y se desplaza sola cuando no entra, con los títulos Horno / Frita fijos arriba; el total, el combo y Siguiente quedan siempre visibles. Revisado en 1366×768 con 4, 9, 12, 16 y 24 gustos.
- **Los horarios de retiro empiezan en la apertura** ("Si son las 12 aparecen a partir de las 12, en vez de a partir del horario de apertura"): el primero es el más tarde entre la próxima marca de 15 minutos y la apertura (a las 12:00 con apertura 19:00, el primero es 19:00). El backend también rechaza una hora antes de la apertura: 400 "La hora de retiro tiene que ser desde la apertura (19:00)". Mostrador sigue valiendo siempre.
- **Símbolos universales sin palabra al lado** ("cuando hay simbolos universales como la X de cerrar, el engranaje de configuracion etc no hace falta poner al lado"; "lo mismo pasa con el salir"): Tomar pedido se cierra solo con la X (sin botón "Cerrar" con texto; con algo anotado sigue preguntando); el engranaje de **Configuración** y **Salir** son íconos solos, con nombre accesible y tooltip, en la misma línea que el perfil al pie del menú ("Dueño ……… ⚙ ⇥"; el engranaje solo para el dueño), también en el menú del teléfono. Ya no hay una entrada "Configuración" con texto. El botón del menú del teléfono (☰) también quedó solo con el ícono.

### Correcciones del dueño (L15–L18)

- **Tomar pedido se cierra al imprimir** ("despues de poner imprimir la pestaña se cierre, si queda abierta parece que algo fallo"): con la comanda impresa, el diálogo se cierra y vuelve a Pedidos (con los mismos parámetros de la dirección), donde aparece el aviso "Pedido N° X impreso para María (local y cocina)." con los avisos de stock si los hubo, hasta que se descarta con la X (ícono solo). Si guardar o imprimir falla, el diálogo queda abierto con el error ("Se guardó el pedido N° X, pero no se pudo imprimir: … La comanda sale sola en unos segundos." cuando ya se había guardado).
- **Pedidos es un tablero** ("las comandas en la pestaña pedidos esten mas compactas"; L18): cuatro columnas de izquierda a derecha, **Tomado** (esperando la impresora), **En preparación**, **Para retirar** y **Retirado**, cada una con su punto, su nombre y cuántos tiene; adentro, las tarjetas de arriba abajo por hora en que salen. Cada columna se desplaza sola y la página no crece: en 1366×768 entran las cuatro una al lado de la otra; en pantallas más angostas el tablero se corre de costado (también con la rueda del mouse) y en el teléfono van una debajo de la otra. Los cancelados se ven con el interruptor **Cancelados** del encabezado (reemplaza a "Ocultar retirados y cancelados"). Arriba, tres indicadores calculados con la lista de la noche: **Abiertos** (ni retirados ni cancelados), **Vendido hoy** (total de los no cancelados) y **Por cobrar** (los no cancelados sin pagar).
- **Tarjetas compactas:** la hora de retiro (o MOSTRADOR) grande con "#41", nombre y teléfono, renglones cortos "3× Carne · horno" (el número de horno con redondel, la frita sin), el total, la pastilla de pago ("Pagado · MP", "Pagado · Efectivo" o "Por cobrar") y, si al imprimir faltó stock, un ícono de aviso con los avisos en su tooltip. **Una sola acción principal** que la pasa a la columna siguiente ("Imprimir" en Tomado, "Para retirar" en En preparación, "Retirado" en Para retirar) y, como íconos con nombre accesible y tooltip, Cobrar (o Anular cobro), Reimprimir y Cancelar. Todos los botones miden al menos 44 px.
- **Primero Para retirar, después Retirado** (L16, L17): el botón que pasa a Para retirar se llama **"Para retirar"** (la palabra "Listo" ya no aparece en pantalla) y una tarjeta en preparación no ofrece Retirado. El backend rechaza Retirado desde En preparación con 409 "Primero pasá el pedido N° X a Para retirar" (antes se aceptaba, decisión L6 #1). `PedidoTest`, `PedidosApiTest` y `CierreCajaApiTest` pasan ahora por Para retirar antes de Retirado.

---

## 2026-11-20 — Costos fijos y punto de equilibrio

Para el dueño: una sección **Costos fijos** en Gestión junta lo que el local paga venda o no venda (luz, gas, alquiler, sueldos…). Cada gasto se carga como viene (semanal, quincenal, mensual, bimestral o anual) y el sistema lo pasa a semana y a mes, con los totales por categoría. Cuando un monto cambia, el anterior queda en el historial con su fecha. La pestaña **Equilibrio** dice cuántas docenas hay que vender por día y por semana para no perder, como un rango del gusto que más deja al que menos, según los días que abre el local.

### Decisiones

- **Cada gasto con su frecuencia** ("Cada gasto con su frecuencia"): "Cargás el monto como viene (semanal, quincenal, mensual, bimestral) y el sistema lo pasa a semana y a mes."
- **Sueldos como un gasto fijo por empleado** ("Un gasto fijo por empleado"): categoría Sueldos, una línea por persona con su monto y frecuencia. La ficha de empleado completa queda para más adelante.
- **Monto actual + historial:** "Al cambiarlo, el anterior queda con su fecha: después se puede ver cómo subió cada gasto."
- **Equilibrio junto con los fijos:** "Fijos + margen del catálogo → cuántas empanadas por semana y por día para no perder."
- **Equilibrio como rango, como los combos:** "Entre 1.800 y 2.100 por semana": del gusto que más deja al que menos. Con ventas se calculará con la mezcla real.
- **Días abiertos configurables, en docenas por día:** "Configurable pero mas que empanadas por dia, docena por dia." Se muestran docenas por semana y por día (÷ días abiertos).
- **Valores por defecto del agente, a confirmar en la revisión:**
  - D1: frecuencias SEMANAL, QUINCENAL, MENSUAL, BIMESTRAL y ANUAL, normalizadas con 52 semanas y 12 meses por año. QUINCENAL son 24 pagos por año. Los totales se llevan como centavos por año exactos: semanal = anual ÷ 52, mensual = anual ÷ 12, redondeados una sola vez (HALF_EVEN).
  - D2: categorías SERVICIOS, ALQUILER, SUELDOS, MANTENIMIENTO, PUBLICIDAD, IMPUESTOS y OTROS; concepto único sin distinguir mayúsculas; borrado lógico (`activo`), los inactivos no cuentan.
  - D3: el historial son filas inmutables (monto, vigente desde). Cambiar el monto agrega una fila, con fecha de hoy por defecto (se puede elegir otra, nunca futura); el monto actual es la última con fecha ≤ hoy. Una fecha ya cargada es 409; un error se corrige agregando otra fila. Se permite una fecha anterior a la del monto actual (corrección tardía): queda en el historial pero no reemplaza al actual.
  - D4: equilibrio semanal = fijos por semana ÷ margen de contribución por empanada, redondeado hacia arriba a empanadas enteras. El producto que más deja da el mínimo y el que menos el máximo (empate: el primero por nombre). Las docenas por semana y por día salen de las empanadas enteras (un solo redondeo, 1 decimal). Sin costo completo o sin precio, el producto no entra y se nombra; con margen ≤ 0 el máximo es "no se cubre" y se nombra. Sin costos fijos, los dos extremos son 0. Usa los márgenes del catálogo por un puerto público nuevo.
  - D5: los días abiertos se guardan en la tabla `configuracion` (clave `finanzas.dias_abiertos`, de 1 a 7; 6 si no está cargada).

### Implementado

- V15: `costo_fijo` (concepto único por `lower(concepto)`, categoría, frecuencia, `activo`, `version`) y `costo_fijo_monto` (monto en centavos > 0, `vigente_desde`, única por costo y fecha).
- Módulo `finanzas` (`allowedDependencies = {"shared", "catalogo"}`; solo del dueño, nunca expuesto al asistente de WhatsApp): `Frecuencia`, `TotalFijo`, `CostoFijo` / `CostoFijoMonto`, `CalculadoraEquilibrio` (función pura), `FinanzasService` y `FinanzasController`.
- API pública de `catalogo`: `MargenesProductos.margenesPorUnidad()` con `MargenUnidad` (precio, costo y margen de una empanada de cada producto activo; los mismos números que la pantalla de márgenes).
- API: `GET` / `POST /api/finanzas/costos-fijos` (`estado=ACTIVOS` por defecto), `GET` / `PUT /api/finanzas/costos-fijos/{id}` (con `version`), `POST /api/finanzas/costos-fijos/{id}/montos`, `POST /api/finanzas/costos-fijos/{id}/desactivar` y `/reactivar`, `GET /api/finanzas/resumen` (por semana y por mes, en total y por categoría), `GET` / `PUT /api/finanzas/configuracion` (`diasAbiertos`) y `GET /api/finanzas/equilibrio` (`semanalFijos`, `diasAbiertos`, `minimo` y `maximo` opcionales, `sinMargen`, `noCubren`; cada extremo con producto, margen por unidad, empanadas y docenas por semana y por día).
- Tests: `FrecuenciaTest`, `CostoFijoTest` y `CalculadoraEquilibrioTest` (dominio) y `FinanzasApiTest` (10 casos por HTTP). La suite completa: 335 tests en verde.
- Frontend: **Costos fijos** en el grupo Gestión (entre Catálogo e Insumos), con subpestañas **Costos fijos** (`/costos-fijos`: totales por semana, por mes y por categoría; alta, edición, cambio de monto con fecha, historial, desactivar y reactivar; el formulario anticipa el monto por semana y por mes) y **Equilibrio** (`/costos-fijos/equilibrio`: el rango en docenas por día y por semana, el selector de días que abre el local y los gustos que no entran o no cubren). `schema.d.ts` regenerado.

### Pendiente

- El equilibrio real, con la mezcla de lo que se vende, llega con los pedidos.
- La ficha de empleado: por ahora cada sueldo es un costo fijo de la categoría Sueldos.
- El anticipo por semana y por mes del formulario puede diferir en ~1 peso del total que calcula el backend (redondea distinto).
- Siguen el margen por canal y el tablero.

---

## 2026-11-19 — Catálogo con precios (tarifas, combos y márgenes)

Para el dueño: una sección **Catálogo** en Gestión dice a cuánto se vende cada empanada y cuánto deja sobre su costo. Cada empanada tiene una tarifa (Común salvo que se le asigne otra, por ejemplo Lomo); la tarifa fija el precio por unidad, y la docena y la media docena salen solas. Las ofertas se arman como combos ("2 docenas y media con lomo a tanto"). Una pestaña **Cotizar** permite probar cuánto sale un pedido, por unidad o con un combo, sin guardar nada.

### Decisiones

- **Tarifas, con Común por defecto** ("vamos con tarifas"). "Las únicas que tienen un precio distinto son las de lomo", y una categoría exclusiva para el lomo "sería raro": hay una tarifa **Común** para el general de las empanadas y tarifas propias con su precio. Común se crea con la base (V14) **sin precio**, porque los precios reales no van al repositorio; el dueño se lo pone desde la pantalla. No se puede desactivar ni renombrar. Todo producto usa Común salvo que se le asigne otra, al crearlo o después.
- **Un solo precio por tarifa: la unidad.** "La docena básica va a ser precio de unidad por 12, lo mismo con la media docena": la docena (× 12) y la media docena (× 6) se muestran calculadas. Se descartó poder cambiar el precio de la docena o la media: una docena más barata es un combo ("Siempre combo").
- **Todo es una surtida.** "Internamente son todas surtidas (las cuentas)": fuera de los combos, cualquier conjunto de empanadas cuesta Σ cantidad × precio por unidad de la tarifa de cada producto (3 de lomo + 9 comunes = 3 × Lomo + 9 × Común). Los descuentos existen solo como combos.
- **Combos que arma el dueño:** nombre, cantidad de empanadas, precio fijo y las tarifas que admite (al menos una): "con lomo" = Común + Lomo, "sin lomo" = Común. Un combo se puede desactivar y reactivar.
- **Margen de contribución, no ganancia neta.** El margen es precio − costo de insumos de la empanada; los gastos fijos se reparten según lo que se vende, así que la ganancia real sale de las ventas y los costos fijos (features siguientes). Por producto: unidad, media docena y docena; "Incompleto" o "Sin receta" cuando el costo no se puede dar, nunca un número sobre un costo parcial. Por combo, antes de saber los gustos: **rango del peor al mejor caso** (todos los gustos admitidos más caros de hacer → todos los más baratos); "Incompleto" si algún producto admitido no tiene costo completo.
- **Fuera de alcance:** productos que no son empanadas ("no entra en el scope por ahora"), disponibilidad y agotado ("Dejarlo para pedidos"), categorías del menú, alias, historial de precios y pedidos. La `presentacion` que esbozaba `docs/arquitectura.md` (y la "presentación" de la entrada de productos) no se usó: la reemplazan las tarifas y los combos.
- **Valores por defecto del agente, a confirmar en la revisión:**
  - D1: precios en centavos (`bigint`, > 0); nombres de tarifas y combos únicos sin distinguir mayúsculas; el catálogo es solo del dueño (`/api/catalogo/**`); los comandos usan la idempotencia (`Idempotency-Key`) y el bloqueo optimista (`version`) existentes.
  - D2: la asignación producto → tarifa vive en `catalogo` (sin fila = Común) y `productos` no sabe nada de precios. Una tarifa en uso (por un producto o un combo activo) no se desactiva: 409 que dice cuántos la usan.
  - D5: la pestaña Cotizar, para probar las reglas antes de que existan los pedidos.

### Implementado

- V14: `tarifa` (precio por unidad nulo solo en Común; a lo sumo una Común y siempre activa), `producto_tarifa` (solo los productos que no usan Común; sin clave foránea a `producto`, como entre módulos), `combo` y `combo_tarifa`.
- Módulo `catalogo` (`allowedDependencies = {"shared", "productos"}`; nadie depende de él): `Tarifa`, `AsignacionTarifa`, `Combo`, `CalculadoraPrecios` (función pura), `MargenFormatos`, `RangoMargen`, `CatalogoService` y `CatalogoController`.
- API pública de `productos` ampliada: `RecetasProductos.costosDe(ids)` y `activosConCosto()` con `CostoProducto`; `EstadoCosto` pasa al paquete público.
- API: `GET` / `POST /api/catalogo/tarifas`, `PUT /api/catalogo/tarifas/{id}` (nombre, precio por unidad, `version`), `POST /api/catalogo/tarifas/{id}/desactivar` y `/reactivar`; `GET` / `PUT /api/catalogo/productos/{id}/tarifa`; `GET` / `POST /api/catalogo/combos`, `PUT /api/catalogo/combos/{id}` (con `version`), `POST /api/catalogo/combos/{id}/desactivar` y `/reactivar`; `GET /api/catalogo/margenes`; `POST /api/catalogo/cotizacion` (combo opcional y líneas producto-cantidad → total, total sin combo y el detalle por línea). Con combo, la cantidad tiene que coincidir y cada empanada ser de una tarifa que el combo admite (400 que dice cuál).
- Tests: `TarifaTest` y `CalculadoraPreciosTest` (dominio) y `CatalogoApiTest` por HTTP.
- Frontend: **Catálogo** en el grupo Gestión, con subpestañas **Márgenes** (`/catalogo`, con el atajo para cambiar la tarifa de cada empanada y el aviso cuando Común todavía no tiene precio), **Tarifas**, **Combos** y **Cotizar**. Selector de tarifa al crear y al editar un producto (Común por defecto). `schema.d.ts` regenerado.

### Pendiente

- Desactivar una tarifa al mismo tiempo que se le asigna a un producto no está bloqueado: las dos operaciones pueden cruzarse y dejar un producto con una tarifa inactiva.
- El margen real por ventas llega con los pedidos ("va a haber registro de ventas con número de cantidad por producto").
- Siguen los costos fijos y el punto de equilibrio.

---

## 2026-11-05 — Stock de insumos y empanadas (libro de movimientos)

Para el dueño: cada insumo y cada empanada muestra cuánto hay. Las compras suman stock solas; desde la lista se egresa ("gasté X de queso") y, editando el insumo o el producto, se corrige el número contado. Al cargar empanadas hechas, el tilde "Usar insumos actuales" descuenta lo que gasta la receta. Insumos y Productos suman una subpestaña **Movimientos** con cada ingreso, egreso y ajuste, su origen y quién lo hizo.

### Decisiones

- **Un solo libro para insumos y empanadas.** En pantalla se ven separados, pero por dentro funcionan igual: un módulo `stock` con un libro genérico (tipo de ítem `INSUMO` / `PRODUCTO`). Cada cambio es un movimiento inmutable (`INGRESO`, `EGRESO`, `AJUSTE`, con cantidad con signo, saldo resultante, origen, motivo, fecha y usuario); el saldo es una caché que se reconstruye sumando los movimientos. Los movimientos no se editan ni se borran: un error se arregla con otro movimiento.
- **Las compras mueven el stock con eventos sincrónicos, en la misma transacción.** `abastecimiento` publica `CompraRegistrada`, `CompraAnulada` y `CompraCorregida`, y `stock` los escucha con un `@EventListener` común (no `@ApplicationModuleListener`): si el stock falla, la compra se revierte. Una compra sin su ingreso de stock sería un libro que miente. Registrar es un `INGRESO` por línea (origen `CO-n`); anular, los movimientos inversos. Editar una compra sin cambios no publica nada.
- **Corregir una compra es UN movimiento neto por insumo** (cantidad nueva − anterior), no "deshacer y volver a cargar". El caso del dueño: "si corrige una compra y pone que en vez de 5 compro 7, se suman exactamente dos". Con el piso en cero, deshacer y rehacer pierde lo que ya se gastó: con 1 g en stock, −5 → 0 y +7 deja 7 en lugar de 3.
- **Piso en cero solo al anular o corregir una compra.** Lo que se compró pudo haberse gastado ya; asumir que no pasa "es muy irresponsable" (dueño), así que se resta lo que hay y el saldo no baja de 0. El movimiento guarda lo que se restó de verdad y lo que se pidió (`solicitada`), así la suma de los movimientos sigue dando el saldo.
- **El egreso manual y el tilde bloquean en lugar de cortar en cero.** Si el stock no alcanza, se avisa (qué falta, cuánto hay y cuánto se pidió) y no se guarda nada. Con el tilde, un solo aviso lista todos los insumos que faltan y sugiere destildar "Usar insumos actuales": si el dueño quiere cargarlas igual, saca el tilde y las empanadas entran sin tocar los insumos.
- **El ajuste se hace editando el número.** Editar → cambiar el stock → el sistema calcula la diferencia y la anota como `AJUSTE` (puede subir o bajar). El formulario manda también el saldo que vio el usuario; si cambió mientras editaba, 409 con el valor actual, en lugar de pisar un movimiento que no vio.
- **Sin receta, no se agrega stock a un producto** (ni ingreso ni ajuste hacia arriba): 409 "No se puede agregar stock a un producto sin receta". En la lista, "Ingresar stock" queda deshabilitado y lo explica.
- **No se cambia la unidad de un insumo con movimientos de stock** (decidido por el dueño): el stock se guarda en la unidad base, así que 5000 g pasarían a ser 5000 u sin que nadie se entere. 409 "No se puede cambiar la unidad de un insumo que ya tiene movimientos de stock. Creá un insumo nuevo y desactivá este." Abastecimiento lo pregunta por un puerto propio (`MovimientosDeInsumos`) que implementa stock, para no crear un ciclo entre módulos.
- **Las empanadas se cuentan enteras:** una cantidad con decimales es 400. Con el tilde, cada insumo baja `cantidad de la receta × N / rinde` (4 decimales), y cada egreso queda enlazado al ingreso de las empanadas (`lote_id`, motivo "N × producto").
- **Todo empieza en 0 y el primer conteo es un ajuste.** El sistema no está en producción y no tiene compras: no hay migración de datos.
- **`/api/stock/**` es solo del dueño**, como insumos, compras y productos.
- **Fuera de alcance:** disponibilidad para la venta, "cantidad previsible", anular un ingreso de empanadas y precios.
- **Nota sobre entradas anteriores:** "Sin stock en esta etapa" (R1, insumos y compras) y "El stock no se muestra hasta que el backend lo modele" (rediseño v2) ya no describen el sistema: el stock existe desde esta entrada, como libro de movimientos y antes de R4. Esas entradas se dejan como estaban, porque registran lo que se decidió en su momento.

### Implementado

- V10 (`saldo_stock`, `movimiento_stock`), sin claves foráneas a tablas de otros módulos y con `CHECK (saldo >= 0)` como última red. Módulo `stock` (depende de `shared`, `usuarios`, `abastecimiento` y `productos`; nadie depende de él): `Saldo`, `Movimiento`, `StockService`, `ComprasEnStock` (el listener) y `StockController`. Bloqueo de saldos con `PESSIMISTIC_WRITE`, siempre productos antes que insumos y por id ascendente.
- APIs públicas nuevas: `CantidadInsumo` y los tres eventos de compra en `abastecimiento` (`anularCompra` recibe ahora quién anula), `RecetasProductos` / `ProductoConReceta` en `productos` y `NombresUsuarios` en `usuarios`.
- API: `GET /api/stock/saldos`, `GET /api/stock/movimientos` (paginado, más nuevos primero), `POST /api/stock/insumos/{id}/egresos`, `PUT /api/stock/insumos/{id}`, `POST /api/stock/productos/{id}/ingresos`, `POST /api/stock/productos/{id}/egresos`, `PUT /api/stock/productos/{id}`.
- Tests: `SaldoTest` (dominio, hoy `StockTest`) y `StockApiTest` por HTTP.
- Frontend: columna de stock en Insumos y Productos; acciones Egresar (insumos y productos) e Ingresar stock (productos, con el tilde); el campo de stock en los diálogos de edición hace el ajuste; subpestañas "Movimientos" (`/insumos/movimientos`, `/productos/movimientos`) con `SubPestanias` y la tabla compartida `MovimientosStock`. Íconos nuevos para ingresar y egresar. `schema.d.ts` regenerado.
- **Tooltip que desbordaba en el celular:** usaba `whitespace-nowrap`, así que una ayuda larga (el aviso de costo incompleto) empujaba la página hacia el costado a 390 px aunque estuviera invisible. Ahora tiene ancho máximo y corta en varias líneas. Lo encontró la verificación en el navegador.

### Correcciones tras la primera revisión del dueño

- **El ajuste es un origen, no un tipo** (dueño: "cuál es su función en el tipo? confundir?"). El tipo dice qué le pasó al stock (`INGRESO` / `EGRESO`) y el origen por qué: un ajuste hacia arriba es un ingreso con origen Ajuste, hacia abajo un egreso. V11 convierte los ajustes existentes según el signo y deja el `CHECK` en `INGRESO` / `EGRESO` (V10 queda igual).
- **Cantidades sin signo en la tabla de movimientos:** "dice que se egresó y la cantidad dice −200". El tipo ya dice la dirección; también la traza del piso en cero ("se pidió 5 kg"). Por dentro la cantidad sigue con signo, para que la suma dé el saldo.
- **Orígenes más cortos:** "Manual" para los ingresos y egresos a mano, "Producción" también para los insumos que gastó una tanda (con "N × producto" abajo).
- **Flechas de orden en Movimientos:** Origen, Cantidad, Saldo, Fecha y Tipo ordenan en la base (`orden=<campo>,<asc|desc>`, lista blanca; desconocido = 400; desempate por id). La cantidad ordena por tamaño, porque se muestra sin signo, y el origen por lo que dice la tabla. Ítem y Usuario no ordenan: son nombres de otros módulos. Nuevo filtro **Origen** (`origen=`).
- **Insumos sin columna Unidad:** el stock ya dice "58 kg"; la unidad pasa a **Ver detalles** (`/insumos/:id`), con el stock, el costo y su última actualización y el estado.
- **"Costo unitario"** en lugar de "Costo por unidad" (lista y detalle de productos).
- **"Nuevo movimiento" en cada subpestaña Movimientos**, con varios ítems a la vez en una sola transacción ("por si no querés ir uno a uno"): una operación para toda la lista (Ingreso / Egreso / Ajuste, decidido por el dueño), y por línea el ítem, la cantidad (en el ajuste, lo contado), el motivo y, para empanadas que entran, "Usar insumos actuales". API `POST /api/stock/insumos/movimientos` y `POST /api/stock/productos/movimientos` (1 a 100 líneas, cada una con su `operacion`): todo o nada, se bloquean todos los saldos antes de aplicar (productos y después insumos, por id), las líneas se aplican en orden (una línea ve lo que dejó la anterior: dos tandas con el tilde comparten insumos), el mismo ítem dos veces es 400 y el error dice la línea ("Línea 2: …"). Las acciones de cada fila siguen.
- **Ingreso manual de insumos** (`POST /api/stock/insumos/{id}/ingresos`, origen Manual, motivo opcional) y **motivo opcional en el ingreso de empanadas**, guardado en el movimiento de las empanadas con o sin el tilde (los insumos gastados siguen diciendo "N × producto").

### Revisión clase a clase (backend)

Propuestas aprobadas una por una por el dueño. Para el dueño no cambia nada en pantalla, salvo que pedir el stock de varios ítems devuelve siempre uno por ítem.

- **V12, la base también cuida el libro** (V10 y V11 quedan igual): clave foránea `movimiento_stock (tipo_item, item_id)` → `saldo_stock`, `CHECK` del signo (`INGRESO` positivo, `EGRESO` negativo o 0 cuando el piso cortó), `CHECK` de orígenes válidos, índice único parcial `(compra_id, item_id, origen)` para que una compra no cuente dos veces, y la columna `version` del saldo.
- **El stock fabrica sus movimientos:** `Saldo` pasa a llamarse `Stock` (la tabla sigue siendo `saldo_stock`) y es el agregado: `ingresar` / `egresar` / `egresarHastaCero` / `ajustar` reciben un contexto (origen, referencia sellada `DeCompra` / `DeLote` / `Ninguna`, motivo, usuario, instante) y devuelven el `Movimiento`; el tipo sale del signo. Fuera el `@Builder` de 11 parámetros. `egresar` lanza `StockInsuficiente` (ítem, disponible, pedido) en lugar de `alcanza()` + `egresar()`. Más de 4 decimales se rechaza. `Movimiento` embebe `ItemStock`. `@Version` en el stock.
- **`StockService` (561 líneas) partido** según la regla del dueño ("máximo normalmente son 200/300"): `ComandosStock`, `Produccion`, `ComprasEnStock`, `ConsultasStock`, `BloqueoDeStock` (dueño del orden de bloqueo) y `MensajesStock` (todos los textos, armados con los datos de las excepciones). Bloqueos, orden y todo-o-nada iguales.
- **"Línea N:" lo decide la web:** el índice de la línea que falló viaja en `ErrorEnLinea`; los endpoints de lista lo muestran y los de un ítem no. Desaparece el `boolean numeradas`. Los textos no cambian.
- **`@CantidadStock`** (`shared/validation`): `@NotNull` + `@PositiveOrZero` + `@Digits(14, 4)` con los mismos mensajes, sobreescribibles por campo; los campos siguen requeridos en el contrato OpenAPI.
- **`GET /api/stock/saldos?ids=`** devuelve exactamente un elemento por id pedido (0 si no tiene fila); sin `ids`, igual que antes.
- **Las compras siguen moviendo el stock en forma sincrónica, a propósito;** `docs/arquitectura.md` §6.3.3 deja escrito cuándo pasar a `@ApplicationModuleListener` (un segundo consumidor, como finanzas, o el bot del dueño).
- Tests: `StockTest` reemplaza a `SaldoTest` (movimientos devueltos, `StockInsuficiente`, escala, ajuste sin cambio); `StockApiTest` verifica después de cada escenario que la suma de los movimientos de cada ítem dé su saldo.

### Idempotencia de los comandos

"Si una persona aprieta 15 veces el botón de guardar compra igualmente se debería mandar una única compra" (dueño). Para el dueño no cambia nada en pantalla: apretar Guardar varias veces, o reintentar después de un corte, guarda una sola vez.

- **`Idempotency-Key` obligatorio** (UUID) en todo lo que crea o mueve algo: registrar, corregir y anular compras; crear, desactivar y reactivar insumos y productos; todos los `POST` de `/api/stock` (de un ítem y en lista) y los ajustes `PUT /api/stock/insumos/{id}` y `PUT /api/stock/productos/{id}`. Sin el encabezado o con algo que no es un UUID: 400.
- **Un mecanismo para todos** (`shared/idempotencia`): `@Idempotente` en el controller; la clave se guarda en la misma transacción que la operación (V13, tabla `idempotencia`). Misma clave = misma respuesta (el mismo 201 con el mismo JSON, o el mismo 204) sin ejecutar de nuevo, también si llegan las dos a la vez; un error no guarda la clave y el reintento se ejecuta; la misma clave para otro pedido es 422 "La clave de idempotencia ya se usó para otro pedido". Las claves duran 24 h y una tarea diaria borra las vencidas.
- **Frontend:** cada envío lleva su clave, que se reusa si el mismo envío se repite sin cambios y se renueva al cambiar el formulario o después de guardar. El contrato OpenAPI declara el encabezado y `schema.d.ts` se regeneró.
- Tests: `IdempotenciaApiTest` (repetido, simultáneo, otro cuerpo u otro endpoint, sin clave, otra clave, error y reintento, anular, lista de stock, ajuste, 24 h, limpieza, contrato); los tests existentes mandan una clave nueva por pedido.

### La unidad de un insumo, en gris cuando ya no se puede cambiar

"No se puede hacer que si ya tiene movimientos el frontend lo ponga en grisesito como que no se puede modificar?" (dueño).

- **`unidadEditable` en `GET /api/insumos` y en la respuesta de `PUT /api/insumos/{id}`:** `true` solo si el insumo no tiene ninguna compra (válida o anulada) ni ningún movimiento de stock, es decir, cuando el backend aceptaría cambiar la unidad. Se calcula para toda la lista con dos consultas (`CompraRepository.insumosConItems` y `MovimientosDeInsumos.conMovimientos`, implementado por stock), sin una consulta por insumo. La regla que manda sigue siendo la de `updateInsumo` (con el insumo bloqueado); esto es solo la pista para la pantalla.
- **"Editar insumo":** antes adivinaba con `costoActualizadoEn` y no veía las compras anuladas ni los ajustes. Ahora, sin `unidadEditable`, "Se mide en" queda deshabilitado (gris) y abajo dice "No se puede cambiar: este insumo ya tiene compras o movimientos de stock. Si la unidad está mal, creá un insumo nuevo y desactivá este."
- **Unidad y stock juntos:** si la unidad todavía se puede cambiar y se cambian las dos cosas, primero se guarda el insumo (nombre y unidad) y después el ajuste, contado en la unidad nueva; al revés, el ajuste le daría un movimiento al insumo y el backend rechazaría la unidad. Desaparece el aviso "Para cambiar la unidad, dejá el stock como está…". Sin cambio de unidad, el ajuste sigue yendo primero.
- **`InsumosPage` (470 líneas) y `ProductosPage` (444) partidos** según la regla del dueño: la página, la tabla de escritorio, la lista del teléfono, las acciones de cada fila, las celdas compartidas y (en insumos) el panel de filtros, cada archivo con menos de 300 líneas. En pantalla no cambia nada.

---

## 2026-11-04 — Orden por columnas (compras, productos, insumos)

### Decisiones

- **Un clic en la cabecera ordena:** el primero de mayor a menor, el siguiente de menor a mayor, y así. Una sola columna a la vez. El orden vive en la URL como los filtros (`?orden=fecha-desc`) y vuelve a la página 1.
- **Compras y productos ordenan en la base** (están paginados): `orden=<campo>,<asc|desc>` contra una lista blanca; un campo o sentido desconocido es 400. Sin `orden`, el orden de siempre. Desempate estable (compras por código e id, productos por id); las compras sin proveedor van al final en los dos sentidos.
- **Productos ordena solo por nombre:** el costo se calcula al leer cada página, así que no se puede ordenar la lista entera por él (`orden=costo,…` es 400); tampoco la cantidad de ingredientes.
- **Insumos ordena en el navegador:** la lista no está paginada a propósito y ya está entera en el cliente. Los insumos sin costo o sin compras van al final en los dos sentidos.
- **En el celular** no hay cabeceras: el panel de Filtros ofrece los mismos órdenes en "Ordenar por".

### Implementado

- Backend: `OrdenCompra` y `OrdenProducto` (en `application/query`) parsean el parámetro y arman el `Sort`; las consultas `search` ya no traen `order by` fijo. `GET /api/compras?orden=` y `GET /api/productos?orden=` documentados en OpenAPI.
- Tests por HTTP: cada campo de compras en los dos sentidos, desempate, combinado con filtro y con la página 2, orden inválido 400; productos por nombre en los dos sentidos, `costo` 400.
- Frontend: `CabeceraOrdenable` (botón dentro de la cabecera, `aria-sort`, flecha en la columna activa, doble chevron en las demás), `OrdenarPor` (select del celular), `useOrdenUrl` y `shared/lib/orden.ts`; usados en Compras, Productos e Insumos. Ícono nuevo `IconoOrdenable`. `schema.d.ts` regenerado.

---

## 2026-11-04 — Menú: grupo Gestión

- **Íconos al tamaño pedido:** el componente base aplicaba `size-6` (24 px) además del tamaño que se le pasaba, y `cn()` no reemplaza clases, así que el orden del CSS decidía y ganaba 24 px. Ahora el tamaño por defecto solo se usa cuando no se pide otro. Verificado en Inicio, Insumos, Compras y Productos: 43 íconos con su tamaño (14, 16, 18 y 28 px).
- En las columnas alineadas a la derecha, la flecha de orden va siempre a la derecha del título, colgando en el espacio entre columnas: así el título termina donde terminan los valores. Compras muestra solo el número de ítems (la columna ya dice "Ítems"). Productos ya no muestra la cantidad de ingredientes.
- **Columnas ordenadas igual en todas las tablas:** código y nombre a la izquierda; el resto pegado a la derecha y alineado a la derecha, desde el borde hacia adentro: acciones, estado, fechas, montos y otros datos. Compras pasa a Código · Proveedor · Ítems · Total · Fecha · Estado · Acciones; el detalle de una compra muestra el costo unitario antes del costo del ítem, como la receta. En insumos, "Costo actual" pasa a "Costo" y "Actualizado" a "Última actualización".
- El cuadrado "CE" se reemplaza por el dibujo del favicon (componente `Logo`), como marcador hasta que exista el logo real. Se quitó el subtítulo "Gestión del local" de la barra lateral: repetía el grupo de abajo.
- "Abastecimiento" y "Cocina" se unen en **Gestión** (Productos, Insumos, Compras): para el dueño es una sola tarea, saber cuánto cuesta lo que hace. Los grupos del menú siguen cómo piensa el usuario, no los módulos del backend (`abastecimiento` y `productos` no cambian). Pedidos, comandas y WhatsApp tendrán su propio grupo.

---

## 2026-11-04 — Productos (empanadas) con receta y costo directo

### Decisiones

- **El producto es la empanada.** La unidad, la docena o la promo son formas de venderla y van en el catálogo con otro nombre (presentación o combo). La docena surtida mezcla productos y se modela aparte.
- **Módulo `productos`** (no `recetas`): la receta es parte del agregado `Producto`, en tablas propias (`receta` uno a uno con PK compartida, `receta_ingrediente`). Un producto puede no tener receta.
- **Cantidades brutas, sin merma:** se carga lo que sale de la bolsa (una tapa, 100 g de queso, cinco ciruelas); la merma ya está adentro. Lo que se quema es un egreso de stock (otro módulo, después).
- **Costo al leer, nunca guardado:** Σ(cantidad × costo unitario vigente) / rinde, redondeado una sola vez a centavos. Si algún insumo nunca se compró, el costo es **incompleto** y no se muestra un número que miente. Es costo de insumos directos (grasa, luz y gas son gastos indirectos, aparte).
- **API pública de `abastecimiento`** (`CostosInsumos`, `CostoInsumo`, `UnidadBase` movida al paquete raíz), con consulta en lote. Sin eventos todavía: aparecen cuando haya algo a qué reaccionar.
- **Insumo desactivado:** una receta no puede incorporarlo (409); si se desactiva después, el detalle lo marca. Si debería impedirse desactivar un insumo que usa una receta quedó pendiente.

### Implementado

- V9 (`producto`, `receta`, `receta_ingrediente`). `Producto`, `Receta`, `IngredienteReceta`, `CostoReceta` (función pura), `ProductosService`, `ProductoController`.
- API: `GET /api/productos` (paginado, `texto`, `estado`), `GET /{id}`, `POST`, `PUT /{id}` (renombrar), `POST /{id}/desactivar|reactivar`, `PUT /{id}/receta` (crea o reemplaza), `DELETE /{id}/receta?version=`. Solo el dueño.
- Tests: `CostoRecetaTest`, `ProductoTest` y `ProductosApiTest` por HTTP.
- Frontend: entrada **Productos** (grupo Cocina) con listado paginado (búsqueda y estado en la URL), columna "Costo por unidad" (monto, "Incompleto" con el motivo o "Sin receta"), acciones con íconos (ver, editar nombre, desactivar/reactivar). Detalles del producto como diálogo sobre la lista (`/productos/:id`): la receta (ingrediente, cantidad, costo unitario, subtotal, ingrediente inactivo marcado) y el costo por unidad; desde ahí se abre el editor de receta (`/productos/:id/receta`): rinde, ingredientes en la unidad base del insumo, sin repetir insumos; guardar sin cambios no envía nada. Crear un producto abre sus detalles para cargarle la receta. Las consultas de productos no usan el cache de 30 s: el costo depende de compras que se registran en otra pantalla.
- `Insignia` suma el tono `aviso`; ícono nuevo `IconoProductos`.

---

## 2026-11-04 — Rediseño v3: bordo y pastel, más compacto y mobile-first real

### Decisiones

- **Paleta bordo y pastel**, a pedido del usuario: barra lateral y botones principales en bordo (`#541203` y derivados), fondo en un tono claro de `#F0D2A8`, paneles crema. Es la versión sobria del rojo y amarillo de "La Casa de las Empanadas". Todos los pares de texto calculados con contraste ≥ 4,5:1.
- **Más compacto**: 14px de texto desde 640px, filas de ~45px, botones de 36px. En el celular los controles siguen en 44px (mínimo para el dedo) y lo que se achica son los márgenes. Los campos de formulario quedan en 16px en todos los anchos para que la tablet no haga zoom.
- **Editar y Anular como íconos**, igual que el ojo, con nombre accesible y tooltip; Anular mantiene su color de peligro y la confirmación. En los diálogos los botones siguen con palabras.
- **Mobile-first de verdad**: en el celular cada compra es una fila de dos líneas (N.º y fecha con el total a la derecha; proveedor, ítems y estado abajo) en lugar de una pila de "etiqueta: valor". Lo mismo en insumos.
- **"No puedo agregar ni quitar ítems"**: se reprodujo y agregar/quitar funcionaban; los botones estaban deshabilitados a propósito (todos los insumos ya usados, o queda un solo ítem) sin decir por qué. Ahora lo explican.
- **El nombre del local** aparece en la barra lateral, el login, el título de la pestaña y el favicon.

### Implementado

- Tokens nuevos en `index.css`; botones, campos, tablas, diálogos, KPI, paginador y tooltip ajustados a la nueva densidad; `ListaMovil` para las filas del celular; ícono de acciones de fila; ayudas en el formulario de ítems.
- `DESIGN.md`, `.impeccable/design.json` y `PRODUCT.md` actualizados.
- Verificación en Chromium a 1440, 768 y 390 px: el ojo abre el detalle, Anular pide confirmación, el menú del celular abre, sin desborde horizontal ni errores de API.

---

## 2026-11-03 — Compras paginadas en la base, detalle aparte y métricas de ejemplo

### Decisiones

- **La paginación la hace la base de datos.** Filtro, orden y página van en el SQL; a Java llegan solo las 20 filas de la página. La lista no carga ítems: el total está guardado y la cantidad de ítems sale de un `COUNT`.
- **Dos DTOs de lectura:** `CompraResumen` (lista) y `CompraDetalle` (popup "Ver detalles", con ítems y costo unitario de esa compra). Los ítems se piden solo al abrir el detalle.
- **"Anuladas" son solo las anuladas a propósito**: las versiones viejas de una edición nunca aparecen (`NOT EXISTS`).
- **Tope de página: 20 por defecto y 100 como máximo.** Una URL que cualquiera puede escribir no debe poder pedir un millón de filas.
- **Fail fast:** un estado inexistente o una fecha mal escrita dan 400, en lugar de ignorarse y mostrar datos equivocados sin que nadie lo note.
- **La búsqueda escapa los comodines:** buscar "50%" encuentra "50%" y no "500".
- **Métricas de ejemplo con etiqueta visible.** Las tarjetas y el gráfico necesitan un endpoint de métricas que todavía no existe; mientras tanto muestran cifras fijas con la marca "Datos de ejemplo". "Últimas compras" e "Insumos sin costo" ya usan datos reales.
- **El ojo para "Ver detalles"**, a pedido del dueño: ícono con nombre accesible y tooltip. Editar y Anular siguen con palabras.
- **Contrato estricto en origen:** se agregó `@NotNull` a los records de lectura en lugar de emparchar los tipos opcionales en el frontend.

### Implementado

- Backend: `CompraRepository.search`, `PatronBusqueda`, `Pagina<T>`, `FiltrosCompra`/`EstadoCompra`, `listCompras`/`getCompra`, `GET /api/compras` paginado y `GET /api/compras/{id}`; alta y edición devuelven `CompraDetalle`. Se borraron `CompraResponse` y el listado completo. 94 tests en verde.
- Frontend: filtros y página enviados a la API y guardados en la URL, paginador, popup de detalle por ruta (`/compras/:id`), editar carga el detalle, botón con ojo y tooltip, `datosDeEjemplo.ts` como único lugar de las cifras de ejemplo.
- Verificación en Chromium a 1440, 768 y 390 px con 24 compras: el ojo abre el detalle, Esc vuelve a la lista, "Siguiente" pasa a la página 2 ("Mostrando 21–24 de 24"), sin desborde horizontal ni errores de API. Corregidos al mirar: el número duplicado en el detalle y el total debajo de los botones en el celular.

---

## 2026-11-03 — Revisión del backend de abastecimiento (clase por clase)

### Decisiones

- **Nomenclatura:** verbos técnicos en inglés y conceptos del dominio en español (`updateCosto`, `addItem`, `nextCodigo`; `anular`, `reemplazoDe`).
- **Invariantes en la entidad, reglas con contexto en el servicio.** "El nombre no puede quedar vacío" y "el total es la suma de los ítems" las garantiza el objeto; "no hay otro insumo con ese nombre" o "no se desactiva si una receta lo usa" las decide el servicio.
- **El total de una compra se guarda** (`total_centavos`) en vez de recalcularse en cada lectura: la compra es inmutable, así que no puede desincronizarse, y las listas ya no necesitan cargar los ítems. Lo mantiene `addItem`, para que nadie tenga que acordarse de calcularlo.
- **Código de negocio separado del id.** La gente ve `codigo`; el `id` es técnico. Una edición genera un registro nuevo que **hereda el código**, así para el usuario es la misma compra. Sale de una secuencia propia y es único solo entre las vigentes (índice único parcial). Era además requisito para paginar: el frontend ya no puede reconstruir la cadena de ediciones si la versión vieja no viene en la página.
- **Lista y detalle separados.** `CompraResumen` para la lista paginada (sin ítems) y `CompraDetalle` para "Ver detalles". Los servicios devuelven records de lectura, no entidades.
- **Paquetes `application/command` y `application/query`**, agrupados por rol en lugar de una carpeta `dto/`.
- **Persistencia sin puertos (ADR 13):** se evaluaron los puertos y la separación dominio/entidad; para la base no se pagan solos en este proyecto. Los servicios externos sí van detrás de puertos.

### Implementado

- `V7__compra_total.sql` (columna `bigint`, backfill desde los ítems, `NOT NULL` y `CHECK`) y `V8__compra_codigo.sql` (secuencia, backfill de las cadenas de ediciones con CTE recursiva, `NOT NULL`, índice único parcial). V8 se probó a mano contra Postgres 18 con cadenas de varias ediciones.
- `Compra.nueva(...)` y `Compra.reemplazoDe(...)` en lugar del constructor más `reemplazarA()`; `CompraRepository.nextCodigo()`; la API expone `codigo` y el frontend lo muestra en lugar del id.
- `CompraTest` (dominio) y tests HTTP de códigos correlativos y de que editar conserva el código y no gasta un número. 70 tests en verde.
- Lección: al renombrar o borrar una migración hay que correr `mvn clean`; si no, la copia vieja en `target/` hace que Flyway encuentre dos con la misma versión.

---

## 2026-11-03 — Rediseño v2: panel estilo ERP

### Decisiones

- **El panel sigue la referencia visual del usuario (un ERP clásico)** en lugar del "talonario de comandas": barra lateral azul oscuro agrupada, migas de pan, tarjetas de indicadores, tablas y fuente Inter. La referencia que elige el usuario manda sobre la dirección anterior.
- **Letra más chica, a pedido del usuario:** base de 15px, nada por debajo de 13px y 16px en los campos de formulario (así el celular no hace zoom). Antes el mínimo era 16px pensando en el dueño; hay que validarlo con él.
- **Crear y editar en popups**, abiertos por ruta (`/compras/nueva`, `/compras/:id/editar`, `/insumos/nuevo`), para que el botón atrás del navegador los cierre y un link lleve directo al formulario.
- **Editar es invisible para el usuario:** la compra editada conserva el número de su primera versión (se sigue `reemplazaA` hasta la raíz) y las versiones reemplazadas no aparecen en ninguna lista, indicador ni gráfico. La historia sigue completa en la base.
- **Las anuladas solo se ven filtrando por estado.**
- **Filtros del lado del cliente, guardados en la URL.** Alcanza con el volumen actual; si crece, se pasan al backend.
- **Indicadores y gráfico solo con datos reales**, calculados con lo que ya devuelve la API. El stock no se muestra hasta que el backend lo modele.
- **"Ítems" en lugar de "renglones del ticket".**

### Implementado

- Componentes compartidos nuevos: `Dialog` (`<dialog>` nativo, foco atrapado, Esc y confirmación si hay cambios sin guardar), `Filtros` + `useFiltrosUrl`, `Tabla` (filas apiladas en el celular), `Kpi`, `Insignia`.
- Compras: tabla con filas expandibles, indicadores del mes, filtros por texto, fechas y estado. Insumos: tabla, indicadores y filtros por texto, unidad y costo. Inicio: tablero con gasto por mes (SVG con tabla accesible) y últimas compras.
- `DESIGN.md`, `.impeccable/design.json` y el surface brief reescritos para este estilo; `PRODUCT.md` actualizado con los tamaños nuevos.
- Verificación: capturas reales a 1440, 768 y 390 px en dos rondas (corregidas las tarjetas apiladas en el celular, la etiqueta del costo partida en dos líneas y el "Limpiar filtros" duplicado); sin desborde horizontal; lint y build en verde.
- Pendiente: el botón atrás del navegador cierra el popup sin preguntar si hay cambios sin guardar (requiere migrar a `createBrowserRouter`).

---

## 2026-11-04 — Código CO-12, insumos editables y ediciones sin cambios

### Decisiones

- **El código de una compra se ve como `CO-12`**, sin ceros a la izquierda (lo pidió el dueño: "CO-1" en vez de "000001"). El formato es del backend: el value object `CodigoCompra` convierte el número en texto y el texto en número. La columna `compra.codigo` sigue siendo `bigint` (orden y secuencia); la API manda los dos, `codigo` (número) y `codigoVisible` (texto).
- **Buscar por código:** si todo lo que se escribió en "Buscar" es un código (`CO-12`, `co-12`, `12`, también `CO-000012`), se busca esa compra exacta (su versión actual, con los demás filtros). Cualquier otro texto sigue buscando por proveedor o insumo.
- **Un insumo se puede renombrar siempre.** Las compras pasadas muestran el nombre nuevo porque apuntan al insumo por id: es el mismo insumo. El nombre sigue siendo único sin importar mayúsculas.
- **La unidad solo se cambia si el insumo no tiene ninguna compra** (ni siquiera anulada): las cantidades guardadas están en esa unidad. Si ya tiene, la salida es crear uno nuevo y desactivar este.
- **Desactivar es un borrado lógico.** El insumo conserva su historia y su costo, pero no se ofrece al cargar compras y el backend lo rechaza. Se ve y se reactiva desde el filtro "Estado". Cuando existan recetas, no se va a poder desactivar uno que use una receta activa (queda un `TODO(recetas)`).
- **Edición concurrente de un insumo:** el cliente manda la `version` que leyó; si no coincide, 409 "Otra persona modificó estos datos…". Registrar o anular una compra recalcula el costo del insumo y también cambia su versión.
- **Editar una compra sin cambios no crea una versión.** Si la fecha, el proveedor (normalizado) y los ítems (insumo, cantidad en unidad base comparada con `compareTo`, costo; en cualquier orden) son iguales, no se anula ni se registra nada y se devuelve la misma compra. La comparación es `Compra.isSameAs`, contra una compra transitoria que nunca se guarda ni consume un código. En la pantalla, "Guardar cambios" sin tocar nada directamente cierra el diálogo, sin pedido.

### Implementado

- Backend: `CodigoCompra`, `codigoVisible` en `CompraResumen` y `CompraDetalle`, filtro `codigo` en `CompraRepository.search`; `PUT /api/insumos/{id}`, `POST /api/insumos/{id}/desactivar` y `/reactivar`, `GET /api/insumos?estado=ACTIVOS|INACTIVOS|TODOS`; `activo` y `version` en `InsumoResponse`; `Insumo.rename/changeUnidadBase/deactivate/activate`; `Compra.isSameAs`. Sin migración nueva.
- Tests: unitarios de `CodigoCompra`, `Insumo` y `Compra.isSameAs`; de API para cada endpoint nuevo (401, 403, caso feliz, cada error con su estado y comprobando por GET que no cambió nada), búsqueda por código y edición sin cambios (no suma filas ni consume la secuencia).
- Frontend: columna "Código" con `CO-12` en tabla, lista del celular, detalle, título de edición e Inicio; acciones de insumo con íconos (editar, desactivar con confirmación, reactivar), diálogo `/insumos/:id/editar`, filtro "Estado" (Activos / Inactivos / Todos), filas inactivas apagadas con la insignia "Inactivo"; `schema.d.ts` regenerado.

---

## 2026-11-03 — Rediseño del panel: "talonario de comandas"

### Decisiones

- **El panel es un talonario de comandas hecho software.** Cada compra es un talón numerado (serie roja, renglones), y una compra editada guarda sus versiones anteriores como copias carbónicas plegadas debajo. Se eligió entre cuatro direcciones; se descartó el CRM gris genérico porque cualquier negocio se vería igual.
- **Mobile-first con barra lateral:** barra lateral fija desde 1024px; abajo de eso, barra superior con un botón "Menú" (ícono y palabra) que abre la misma barra como cajón. El uso real es PC y tablet del local, con el celular de vez en cuando.
- **Pensado para un dueño mayor y poco técnico:** texto de 17px como mínimo de cuerpo, controles de 44px o más, etiquetas con palabras (nada de íconos solos), contraste AA y confirmación antes de anular.
- **"Editar" en vez de "Corregir"**, porque es la palabra que se usa. Por debajo sigue siendo anular y reemplazar.
- **Las compras anuladas no se muestran** salvo que se active "Ver anuladas". Deshacer una anulación queda como una feature de backend pendiente.
- **Una sola tipografía (Archivo)**, condensada para series y cifras, con números tabulares en toda la plata. La marca real del local todavía no llegó: `DESIGN.md` explica cómo encajarla en los roles de color.

### Implementado

- Shell nuevo (`AppLayout`) con cajón accesible (foco atrapado, Esc, fondo y "Saltar al contenido"); login, carga y error de sesión rediseñados.
- `TalonCompra` (talón y copias carbónicas), interruptor "Ver anuladas", ruta `/compras/:id/editar`; insumos con el costo por kg/l/u al frente y resaltado de los costos nuevos hasta que se ven.
- Íconos SVG propios, skeletons, estados vacíos y de error con "Reintentar".
- `PRODUCT.md` (verdad del producto) y `DESIGN.md` + `.impeccable/design.json` (sistema visual) para que las pantallas futuras lo hereden.
- Verificación: capturas en un navegador real a 1440, 768 y 390 px; dos rondas de crítica y corrección (ancho de los talones, campo de costo en el celular, login vacío, rol duplicado); sin desborde horizontal; detector de patrones sin hallazgos; lint y build en verde. **Sin revisor final independiente:** el agente que pide el skill no está disponible en este entorno.

---

## 2026-11-03 — Corregir una compra

### Decisiones

- **Las compras se pueden "editar", pero por debajo no se pisan.** Corregir anula la original y registra el reemplazo **en una sola transacción**, y el reemplazo guarda `reemplaza_a`. Para el usuario es un editar con el formulario ya cargado; en los datos queda la historia completa, como una nota de crédito con su factura nueva. Se descartó editar en el lugar con tiempo límite: borra el "antes" (que necesitan las alertas de inflación y el "deshacer" del chatbot) y el límite es arbitrario.
- **Sin tiempo límite.** Corregir no pierde nada, así que siempre es seguro.
- **Cadena de versiones.** Se puede corregir todas las veces que haga falta (1 → 2 → 3). Cada fila se reemplaza una sola vez (`UNIQUE` en `reemplaza_a`), así la cadena tiene un único final válido. El costo ya usa solo compras no anuladas, por lo que "vale lo último" sale solo.
- **Si el reemplazo es inválido, no cambia nada:** la transacción se revierte y la original sigue vigente.
- **Se recalcula el costo de los insumos de las dos versiones.** Un insumo que se quitó en la corrección vuelve a su costo anterior.

### Implementado

- `V6__compra_reemplazo.sql`; `Compra.reemplazarA`; `AbastecimientoService.corregirCompra` (lock de la original y de los insumos de ambas versiones, en orden); `POST /api/compras/{id}/corregir`; `CompraResponse` con `reemplazaA` y `reemplazadaPor`.
- 7 tests nuevos (63 en total, en verde).
- Frontend: botón "Corregir" en cada compra vigente, pantalla `/compras/:id/corregir` con el formulario precargado (las cantidades enteras en kg o l vuelven a kg o l), y las etiquetas "Corregida" y "corrección de una versión anterior". El formulario de carga pasó a `CompraForm`, compartido entre cargar y corregir.
- Lint y build en verde. **No se probó en un navegador.**

---

## 2026-11-03 — R1: pantallas de insumos y compras (frontend)

### Decisiones

- **React Router + TanStack Query entran ahora**, con la primera feature que tiene más de una pantalla. Router: cada pantalla tiene su URL (se puede recargar, volver atrás, abrir un link directo). TanStack Query: cachea lo que viene del servidor, maneja cargando/error y vuelve a pedir los datos cuando cambian.
- **Invalidación en vez de actualizar el caché a mano.** Después de registrar o anular una compra se marcan como viejas las compras **y** los insumos, porque el costo lo recalcula el backend. El frontend no repite esa lógica: vuelve a preguntar.
- **El frontend no calcula costos.** Solo formatea lo que devuelve la API. El total de la compra que se ve mientras se carga es una vista previa; el que vale es el del backend.
- **Pesos en pantalla, centavos en la API.** Se escribe "10.000" o "10000,50" y se convierte a centavos en un solo lugar (`shared/lib/dinero.ts`). El costo unitario se muestra como piensa el dueño ($/kg, $/l, $/u), con el $/g como detalle.
- **Las fechas de negocio no pasan por `Date`.** `new Date("2026-11-02")` es medianoche UTC, que en Argentina todavía es el 1/11.
- **Validación en el formulario solo para guiar.** El formulario avisa los errores obvios (renglón sin insumo, cantidad con 5 decimales) y oculta los insumos ya usados. La regla real la sigue aplicando el backend, y sus mensajes se muestran tal cual.
- **Empleados no ven Insumos ni Compras.** Es una decisión de experiencia de uso; la seguridad sigue siendo el 403 del backend.

### Implementado

- `main.tsx` con `QueryClientProvider` y `BrowserRouter`; `app/queryClient.ts` (sin reintentos para los 4xx); `app/AppRoutes.tsx`, `app/AppLayout.tsx` (navegación) y `app/SoloDuenio.tsx`. Al cerrar sesión se limpia el caché.
- `features/abastecimiento/`: `abastecimientoApi.ts` (tipos generados desde OpenAPI), `queries.ts`, `unidades.ts`, `InsumosPage` (lista con costo vigente y alta), `ComprasPage` (tickets, total, anular con confirmación), `NuevaCompraPage` (fecha, proveedor, renglones dinámicos, total en vivo).
- `shared/`: `lib/dinero.ts`, `lib/fechas.ts`, `lib/errores.ts`; `ui/Select`, `ui/PageHeader`, `ui/EmptyState`. Inicio con accesos directos para el dueño.
- `schema.d.ts` regenerado con los endpoints de abastecimiento.
- Verificación: lint y build en verde; prueba de humo a través del proxy de Vite (login, alta de insumos, compra de dos renglones, costo recalculado, error 400 con su mensaje, link directo a `/compras/nueva`); helpers de formato probados con los ejemplos reales. **No se probó en un navegador:** falta mirarlo en la tablet.

---

## 2026-11-03 — Abastecimiento: validación declarativa, `shared` ordenado y hallazgos de la revisión

### Decisiones

- **Validación en tres niveles, según qué necesita la regla.** El DTO web valida solo la forma (`@NotNull`), porque además define los tipos TypeScript. Las reglas de un campo (cantidad positiva, hasta 4 decimales, fecha no futura, costo positivo, lista no vacía) son anotaciones en el comando `RegistrarCompra`, validado con `@Validated` en el servicio: así el chatbot del dueño (R2) recibe las mismas reglas que la pantalla. Lo que necesita la base de datos o el insumo cargado (que exista, que esté activo, que no esté repetido, que la unidad sea compatible) queda en código: una anotación que consulta la base de datos valida algo que igual se va a cargar, y la respuesta puede cambiar entre la validación y el uso.
- **`@PastOrPresent` con nuestro reloj.** Hibernate Validator acepta un `ClockProvider`; se lo conecta al `Clock` del sistema con la zona de Argentina, así "hoy" es el del negocio y los tests lo controlan.
- **`@Digits(integer = 14, fraction = 4)` copia la forma de `numeric(18,4)`.** Sin eso, `0.00001` se redondeaba a 0 y un número gigante desbordaba la columna, y los dos terminaban en un 500. La conversión kg → g multiplica por 1000, así que el dominio también controla el valor ya convertido.
- **`shared` en subpaquetes** (`exception`, `persistence`, `config`). Como `shared` es un módulo `OPEN`, Modulith expone también sus subpaquetes; en un módulo cerrado haría falta `@NamedInterface`.
- **Lombok donde saca código repetitivo, no donde define intención.** `@StandardException` para las excepciones; los constructores de entidades siguen escritos a mano porque protegen invariantes (un `@AllArgsConstructor` permitiría inventar el costo o la versión).
- **Errores de concurrencia con su status real.** Anular bloquea la compra antes de mirar si ya estaba anulada (dos anulaciones simultáneas dan 204 y 409, no 204 dos veces). Un nombre de insumo duplicado por una carrera da 409 (el índice único lo frena). Una edición concurrente (`@Version`) da 409.
- **La cookie vieja en el historial de Git se deja.** Era una sesión de localhost sin valor; no justifica reescribir el historial, aunque el repo se haga público.

### Implementado

- `RegistrarCompra` con Bean Validation; `AbastecimientoService` con `@Validated`, sin los `if` de campo; `Compra.agregarItem` solo con reglas de contexto y el límite de la cantidad convertida.
- `ApiExceptionHandler`: `ConstraintViolationException` → 400 y `ObjectOptimisticLockingFailureException` → 409. `ValidationConfig` con el `ClockProvider`.
- `CompraRepository.bloquear(id)` (`SELECT … FOR UPDATE`) para anular.
- Tests nuevos: costo negativo, body vacío, cantidad con 5 decimales, cantidad que no entra en la columna y cantidad que desborda al convertir a la unidad base.
- **Bug de tests corregido:** `SecurityMockMvcRequestPostProcessors.csrf()` reemplaza para siempre el repositorio CSRF del contexto de Spring compartido entre clases de test, y `AuthFlowTest` fallaba si corría después de `AbastecimientoApiTest`. Ahora esos tests usan CSRF real (cookie + header). La suite se verificó en dos órdenes distintos.
- Revisión externa (riesgo, resiliencia y confiabilidad) aprobada; sus observaciones son las que se resuelven en esta entrada.

---

## 2026-11-03 — R1: insumos y compras (backend)

Primera pieza del costeo: saber cuánto cuesta hoy cada insumo, para después calcular el costo de cada empanada.

### Decisiones

- **Orden de R1: costeo primero.** Insumos y compras → recetas → catálogo; pedidos y comanda después. Trade-off aceptado: el costeo da visibilidad, pero no le saca el papel al local.
- **La compra es un hecho; el costo por unidad es un dato derivado.** Se guarda lo que pasó ("1 kg de queso por $10.000") y se deriva el costo por gramo. Las compras no se editan ni se borran: se anulan.
- **Compra = cabecera + detalle.** Un ticket del mayorista trae varios insumos: se anula entero y conserva proveedor y fecha.
- **`fecha` ≠ `creado_en`.** Cuándo se compró no es cuándo se cargó. El último precio se decide por `fecha`, así un ticket viejo cargado tarde no pisa el costo de una compra más nueva.
- **Costo de reposición (último precio), no el más alto ni FIFO ni promedio.** FIFO y el promedio ponderado necesitan saber el stock exacto, que no es confiable (merma, errores de carga). "El más alto" se queda pegado ante una oferta o una compra de emergencia cara.
- **Sin stock en esta etapa.** "Egresos" de insumos y stock quedan para R4; la disponibilidad para vender se resolverá en operación (producidas por jornada − vendidas + botón agotado), pendiente de confirmar cómo produce la cocina.
- **Compras y gastos son tablas distintas.** Se unifica por comportamiento, no por apariencia: una compra de insumo cambia costos de recetas, la luz no. La vista de "toda la plata que sale" se arma en `finanzas` leyendo ambas. Los costos fijos son configuración, no filas generadas automáticamente.
- **El costo guardado en el insumo es una caché (desnormalización).** No por rendimiento (con estos volúmenes no importa), sino por fronteras entre módulos (`recetas` no tiene que conocer cómo funcionan las compras) y porque detectar "el costo cambió" necesita un valor anterior. Riesgo: desincronización; se mitiga con un único escritor, una función pura que lo reconstruye y tests.
- **Pensado para el chatbot del dueño (R2) sin construirlo.** Conversión de unidades y validaciones en el dominio, un único caso de uso para todos los canales y el campo `origen` (`MANUAL` / `ASISTENTE`). Alias de insumos y "100 lucas" quedan para el intérprete de R2.
- **Solo el dueño** ve y carga insumos y compras (los costos revelan el margen). Se puede abrir a empleados cambiando una regla.

### Implementado

- Migración `V5__abastecimiento.sql`: `insumo` (nombre único sin distinguir mayúsculas, `costo_unitario numeric(18,6)`, `version`), `compra` y `compra_item`, con `CHECK` como red de seguridad.
- Módulo `abastecimiento` (Modulith, depende solo de `shared` y `usuarios`):
  - Dominio: `UnidadCompra` (kg→g, l→ml, rechaza unidades incompatibles), `CostoVigente` (función pura, escala 6, `HALF_EVEN`), `Compra.agregarItem` con las validaciones, `Insumo.actualizarCosto`.
  - Aplicación: `AbastecimientoService` registra y anula compras y recalcula el costo con `SELECT … FOR UPDATE` sobre los insumos afectados.
  - API (`DUENIO`): `GET/POST /api/insumos`, `GET/POST /api/compras`, `POST /api/compras/{id}/anular`.
- `shared`: `DatoInvalidoException` (400), `NoEncontradoException` (404), `ConflictoException` (409) y `ClockConfig.ZONA_NEGOCIO`.
- Tests: dominio puro (conversión y costo, con los ejemplos reales: 1 kg de queso a $10.000 → $10/g; 15 tapas a $15.000 → $1.000/u) y 23 tests HTTP (permisos, ticket viejo, anulación, validaciones sin efectos).
- Pendiente: pantallas del frontend (próximo paso, clase por clase).

---

## 2026-11-02 — Limpieza posterior a R0

### Decisiones

- **El código manda sobre los documentos de planificación.** Los documentos previos al desarrollo (login con Google, módulo `Dinero`, etc.) quedaron desactualizados; `docs/arquitectura.md` y el `README.md` se alinean con lo que existe hoy y marcan como *(previsto)* o *pendiente* lo que todavía no está.
- **Un archivo de cookies no se versiona.** `backend/cookies.txt` (cookie `SESSION` generada con curl en pruebas manuales) se sacó del índice de Git y se ignora. Era una sesión de desarrollo contra `localhost`, así que no hace falta reescribir el historial, pero el patrón es peligroso: el mismo comando contra producción filtraría una sesión válida.
- **No se cambia código por una sospecha.** Se sospechaba que `@ExceptionHandler(Exception.class)` en `ApiExceptionHandler` convertía en 500 las excepciones propias de Spring MVC (`ResponseStatusException`, validación, JSON mal formado, método no permitido). Un test demostró que no: Spring Boot registra su `ProblemDetailsExceptionHandler` con `@Order(0)`, así que se consulta antes que nuestro `@RestControllerAdvice` (que tiene la prioridad más baja por defecto) y resuelve esas excepciones con su status correcto. El handler propio solo atrapa lo realmente inesperado. El test queda como protección por si alguien cambia ese orden.
- **Sin dependencias ni clases muertas.** Se quitó `spring-boot-starter-security-oauth2-client` (y su starter de test), que había quedado de cuando el login era con Google, y la interfaz `UsuarioService` vacía junto con su implementación. Menos superficie, menos configuración automática que nadie usa.

### Implementado

- `ErrorHandlingTest` + `testsupport/ErrorTestController`: fija que `ResponseStatusException` → su status (409), body inválido → 400, JSON mal formado → 400, método incorrecto → 405 y excepción inesperada → 500 genérico sin filtrar detalles internos. El controller de prueba vive fuera del paquete base para que el *component scan* no lo levante en otros tests.
- `.gitignore`: ignora `cookies.txt` y `*.cookies`.
- `pom.xml`: sin los starters de OAuth2.
- `docs/arquitectura.md`: rol `DUENIO` (como en el código), claves `bigint` identity (como en las migraciones), qué tablas existen hoy, roles por ruta en `SecurityConfig`, y archivos/herramientas previstos marcados como tales (despliegue de producción, MapStruct, ArchUnit explícito, Sentry, hilos virtuales).
- `README.md`: estructura de `deploy/` y fila de tests alineadas con el estado real.
