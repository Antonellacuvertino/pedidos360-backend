# Guía de presentación | Pedidos360 EP6

**Duración sugerida: 8 minutos y 30 segundos.** La demostración se realiza sobre AWS, no en `localhost`.

## Antes de presentar

- Abre [Pedidos360](https://tth2b9rzhi.execute-api.us-east-1.amazonaws.com), la consola de AWS en `us-east-1` y Microsoft Entra en el tenant de la demo.
- En pestañas separadas, deja abiertos [Kafka UI](https://kafka.100-52-32-209.sslip.io), [RabbitMQ](https://rabbit.100-52-32-209.sslip.io) y Postman. Inicia sesión antes de compartir pantalla. No muestres credenciales, `.env` ni el token completo.
- Ensaya con productos que tengan stock. Para el antifraude, reserva la tarjeta ficticia terminada en `02` y deja vencer cualquier bloqueo previo.

## Guion de la demo

| Tiempo | Qué mostrar | Qué explicar |
| --- | --- | --- |
| 0:00–1:30 | AWS: EC2, `Pedidos360-EP6-Frontend` y `Pedidos360-EP6`. Entra: tenant, usuarios y roles. | «El Gateway del frontend sirve Angular desde EC2. El backend tiene otro Gateway, con rutas por servicio, JWT Authorizer y CORS para el origen del frontend. El acceso al backend va por VPC Link y un balanceador interno». |
| 1:30–2:30 | Iniciar sesión con Microsoft. En **Mi cuenta → Acceso y pruebas de API**, mostrar los claims. En Postman, comparar `401` y `200`. | «Entra emite el token mediante OAuth 2.0 con PKCE; OpenID Connect identifica al usuario. MSAL adjunta el access token y tanto Gateway como Spring lo validan». |
| 2:30–4:00 | Abrir un producto y agregarlo. Mostrar **Para ti**, pagar en el carrito y abrir **Mi cuenta → Mis pedidos**. | «Productos emite una interacción a Kafka. Analítica usa la última selección para sugerir un complemento. El pedido se guarda tras el procesamiento asíncrono». |
| 4:00–5:00 | En otro carrito, demostrar el bloqueo con la terminación `02`. | «La tarjeta no viene bloqueada. Dos rechazos de prueba permiten repetir la operación; el tercer intento en la ventana de diez segundos activa el bloqueo de 60 segundos». |
| 5:00–6:40 | EC2 de streaming: Compose, tres ZooKeeper y tres brokers. Kafka UI: tópicos, particiones, réplicas y un mensaje. | «Kafka conserva eventos para leerlos de nuevo. ZooKeeper coordina el clúster en el modo que desplegamos, pero no guarda los eventos». |
| 6:40–7:50 | RabbitMQ: dos nodos, colas, DLQ y exchanges de tipo `topic` y `direct`. | «Mantuvimos las órdenes, el stock, los avisos y la auditoría en colas porque son tareas que deben completarse o quedar pendientes de revisión». |
| 7:50–8:30 | Mostrar ambos repositorios y cerrar con una limitación. | «Las réplicas de Kafka están en la misma EC2; toleran un fallo de broker, no el de esa máquina completa. Webpay está en integración, sin cobros reales». |

## Pruebas rápidas

### Postman y permisos

Importa la [colección EP6](../postman/Pedidos360-EP6.postman_collection.json) y el [entorno AWS](../postman/Pedidos360-EP6-AWS.postman_environment.json) en un workspace de Postman. Selecciona **Pedidos360 EP6 AWS**. En la app, abre **Mi cuenta → Acceso y pruebas de API → Copiar token**. Pega solo el valor, sin `Bearer`, en la variable local `access_token`; no lo compartas ni lo exportes. Envía las solicitudes por separado, no toda la colección.

| Solicitud | Resultado esperado |
| --- | --- |
| **01 Público** | `200` sin token. |
| **02 Productos sin token** / **03 Productos con token** | `401` sin autenticación, `200` con un token vigente. |
| **09 Mis pedidos** | `200` con registros de esa cuenta. Otra cuenta no debe recibir las mismas compras. |
| **10 Pedidos globales (admin)** | `200` con `Pedidos.Admin`; `403` con `Pedidos.Operador` y el scope de lectura. |
| **06 Pago simulado** y **07 Estado de tarjeta** | Con `tarjeta_id=2`, tres envíos rápidos a **06**: `402`, `402`, `429`. Luego **07** muestra `bloqueado: true`. Esta prueba no crea pedidos. |

En AWS, muestra **Routes**, **Authorization**, **CORS** e **Integrations** del Gateway backend. En el Gateway frontend, abre `GET /` y `GET /{proxy+}`. CORS permite que el navegador consuma la API desde el dominio de la tienda; no autentica al usuario.

### Compra y comprobante

- **Webpay de prueba:** en el carrito, elige ese medio y continúa al formulario de Transbank. Usa [su Visa oficial de prueba](https://transbankdevelopers.com/documentacion/como_empezar#tarjetas-de-prueba) `4051 8856 0044 6623`, fecha futura y CVV `123`. En la autenticación simulada usa RUT `11.111.111-1` y clave `123`. No uses datos reales. Muestra el regreso al carrito y el comprobante solo si se confirma.
- **Alternativa:** selecciona **Pago simulado** con `0000 0000 0000 0001` para la compra aprobada. Para el bloqueo cambia a `0000 0000 0000 0002`. El control propio de frecuencia se prueba con el simulador; Pedidos360 no recibe el número de tarjeta de Webpay.
- **Historial:** en **Mi cuenta → Mis pedidos**, actualiza después de unos segundos si la orden todavía está en proceso. Las compras simuladas antiguas sin cuenta registrada no se asignan por coincidencia de cliente.

### Kafka, ZooKeeper y RabbitMQ

En **AWS → EC2 → `p360-ep6-streaming` → Conectar → Session Manager**:

```bash
cd /opt/pedidos360/backend
sudo docker compose -p pedidos360-ep6 --env-file deploy/.env.node \
  -f deploy/compose.kafka.yml ps
```

- En **Kafka UI → Brokers**, muestra tres brokers. En **Topics**, abre `product-views` y `payment-attempts`: ambos tienen **3 particiones y factor de replicación 3**. En **Messages** identifica clave, partición y offset. En **Consumer Groups** muestra el grupo de Analítica y su lag, es decir, cuánto le falta por consumir.
- En **RabbitMQ → Overview**, muestra los dos nodos. En **Queues and Streams**, revisa `orders`, `stock`, `notifications` y `audit`, cada una con `.queue` y `.dlq`. En **Exchanges**, muestra `orders.exchange` (`topic`) y `notifications.exchange` o `dlx.exchange` (`direct`). Un contador en cero no demuestra un error; muestra también la configuración DLX y sus bindings. No purgues las colas.
- ZooKeeper no es WebSockets. El primero coordina el clúster; WebSockets sería un canal para actualizar la interfaz en tiempo real. El dashboard de esta entrega consulta por HTTP.

Para profundizar: [arquitectura y decisiones](INFORME_EP6.md) · [repositorio frontend](https://github.com/Antonellacuvertino/pedidos360-frontend).
