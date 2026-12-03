# Pedidos360 | Backend EP6

API y microservicios de una tienda de prueba. El recorrido principal es consultar el catálogo, pagar en el carrito y revisar los pedidos de la cuenta. RabbitMQ procesa las órdenes y Kafka registra las interacciones que alimentan las recomendaciones y las métricas.

## Revisar la entrega

1. [Abrir Pedidos360 en AWS](https://tth2b9rzhi.execute-api.us-east-1.amazonaws.com) y entrar con una cuenta autorizada en Microsoft Entra.
2. Consultar el [informe EP6](docs/INFORME_EP6.md) para ver cómo se comunican los servicios y por qué usamos dos sistemas de mensajería.
3. Seguir la [guía de presentación](docs/PRESENTACION_EP6.md) para repetir las pruebas desde AWS y Postman. El [frontend Angular](https://github.com/Antonellacuvertino/pedidos360-frontend) está en un repositorio separado.

## Accesos para la demo

| Servicio | Dirección |
| --- | --- |
| Gateway frontend | [Pedidos360](https://tth2b9rzhi.execute-api.us-east-1.amazonaws.com) |
| Gateway backend | [Prueba pública](https://l9xrwlo874.execute-api.us-east-1.amazonaws.com/api/v1/public) |
| Kafka UI | [Brokers, tópicos y grupos](https://kafka.100-52-32-209.sslip.io) (acceso restringido) |
| RabbitMQ | [Nodos, colas y exchanges](https://rabbit.100-52-32-209.sslip.io) (acceso restringido) |

## Dónde está el código

| Módulo | Qué revisar |
| --- | --- |
| [Pedidos](ms-pedidos/) y [Pagos](ms-pagos/) | Historial por cuenta, confirmación de Webpay de prueba y bloqueo de intentos repetidos en el simulador. |
| [Productos](ms-productos/) y [Analítica](ms-analytics/) | Catálogo inicial, publicación de `product-views`, recomendaciones y lectura de `payment-attempts`. |
| [Clientes](ms-clientes/), [Notificaciones](notifications-service/) y [Auditoría](ms-auditoria/) | Datos comerciales, avisos y registro de eventos de pedidos. |
| [BFF](bff-pedidos360/) y [Seguridad](common-security/) | Pruebas HTTP, resumen administrativo y validación de JWT. |
| [Admin Kafka](kafka-admin-service/) y [Admin RabbitMQ](rabbit-admin-service/) | Operaciones de administración de tópicos, colas, exchanges y bindings. |
| [Despliegue](deploy/) y [Postman](postman/) | Compose de [Kafka](deploy/compose.kafka.yml), [PostgreSQL y RabbitMQ](deploy/compose.infrastructure.yml), y colección de pruebas sin tokens. |

`GET /api/v1/pedidos/mios` devuelve hasta 30 registros de la cuenta autenticada. Los listados globales de pedidos y resumen requieren `Pedidos.Admin`.

## Compilar y probar

Con Java 21 y Maven:

```bash
mvn test
mvn -DskipTests package
```

Para la evaluación se usa el despliegue AWS. La [plantilla de variables](.env.example) contiene solo configuración pública y marcadores; `.env`, contraseñas y tokens se mantienen fuera de Git.
