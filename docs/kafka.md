# Mensajería con Kafka (Evaluación Parcial N° 5)

Este documento describe el flujo de **streaming y analítica** que se agregó al
sistema de solicitudes, en paralelo al flujo RabbitMQ ya existente. RabbitMQ
sigue siendo el bus de eventos de negocio (notificaciones con ACK manual y DLQ);
Kafka se usa para **distribución de eventos a varios consumidores** y para
**analítica en tiempo real**.

## 1. Topología de tópicos

| Tópico | Particiones | Réplicas | `cleanup.policy` | Retención | Uso |
|:-------|:-----------:|:--------:|:-----------------|:----------|:----|
| `solicitudes.eventos` | 3 | 2 | `delete` | 7 días | Eventos de dominio publicados por el backend (`solicitud.creada`, `solicitud.evaluada`, `solicitud.eliminada`). |
| `solicitudes.analitica` | 3 | 2 | `compact,delete` | 30 días | Snapshots del agregado de analítica. Clave `global`: Kafka conserva el último resumen por clave. |
| `solicitudes.eventos.DLT` | 1 | 2 | `delete` | 14 días | Mensajes que agotaron reintentos o que no son reintentables. |

La topología se declara de forma idempotente con beans `NewTopic` en
`backend/.../KafkaPublicacionConfig.java`, `analitica-service/.../KafkaTopicsConfig.java`
y `admin-kafka-service` (valores por defecto de la API). Si el tópico ya existe
con otras particiones, Kafka no lo recrea: los cambios se hacen por la API de
administración.

### ¿Por qué 3 particiones?

Es el paralelismo máximo por defecto: los consumidores usan `concurrency: 3`, de
modo que una instancia puede tomar las 3 particiones y, al levantar más
instancias del mismo servicio, Kafka reparte las particiones entre ellas. La
clave de cada evento es el `solicitudId`, así que todos los eventos de una misma
solicitud caen en la misma partición y se procesan en orden.

## 2. Productores

- **Backend** (`SolicitudKafkaPublisher`): publica en `solicitudes.eventos` al
  crear, evaluar o eliminar una solicitud. Publica en modo *best-effort*: si
  Kafka no está disponible, registra un `WARN` y la operación HTTP continúa. El
  productor tiene `max.block.ms=3000`, `request.timeout.ms=5000` y
  `delivery.timeout.ms=10000` para no colgar el request. La configuración
  avanzada es `acks=all`, idempotencia, `retries=3`, `linger.ms=5`,
  `compression.type=snappy` y `batch.size=16384`.
- **analitica-service** (`AnaliticaService`): publica el snapshot agregado en
  `solicitudes.analitica` con clave `global`, y expone `POST /api/analitica/simular`
  para inyectar un evento de prueba en `solicitudes.eventos` sin depender del
  backend ni de RabbitMQ.

## 3. Consumidores y consumer groups

| Grupo | Servicio | Tópico | Propósito |
|:------|:---------|:-------|:----------|
| `notificaciones-kafka` | notificaciones-service | `solicitudes.eventos` | Notificaciones de creación/evaluación. |
| `auditoria-kafka` | notificaciones-service | `solicitudes.eventos` | Registro de auditoría. **Fan-out**: recibe los mismos eventos que notificaciones. |
| `analitica-kafka` | analitica-service | `solicitudes.eventos` | Agrega contadores por tipo/estado. |
| `analitica-resumen-kafka` | analitica-service | `solicitudes.analitica` | Consume su propio snapshot compactado (prueba de que el agregado viaja por Kafka). |
| `notificaciones-dlt` | notificaciones-service | `solicitudes.eventos.DLT` | Log de mensajes muertos (bytes crudos). |
| `analitica-dlt` | analitica-service | `solicitudes.eventos.DLT` | Log de mensajes muertos (bytes crudos). |

El fan-out funciona porque cada grupo tiene su propio offset. Importante: la
deduplicación por `eventId` también está **separada por ámbito**
(`IdempotenciaKafka.primeraVez("notificacion", eventId)` vs.
`"auditoria"`). Si ambos consumidores compartieran un único conjunto, el segundo
descartaría el evento como duplicado.

## 4. Manejo de errores, reintentos y DLT

Ambos servicios consumidores configuran `DefaultErrorHandler`:

1. **Reintentos**: `ExponentialBackOffWithMaxRetries(3)` con intervalos de
   1 s, 2 s y 4 s.
2. **No reintentables**: `IllegalArgumentException`, `NoReintentableException`,
   `SerializationException`, `DeserializationException`,
   `MethodArgumentNotValidException` y `ConstraintViolationException` van directo
   al DLT (no tiene sentido reintentar un payload inválido).
3. **DLT**: `DeadLetterPublishingRecoverer` publica en
   `solicitudes.eventos.DLT` y agrega las cabeceras `kafka_dlt-*` (tópico,
   partición, offset y excepción originales).
4. **Observabilidad**: cada reintento se registra con el número de intento y el
   `DltLogConsumer` lee el tópico muerto con `ByteArrayDeserializer` para poder
   loguear incluso un payload que no sea JSON, sin entrar en un bucle de fallos.

La validación es doble. **Bean Validation** declara las reglas en el DTO
(`@NotBlank` en `eventId`/`evento`, `@NotNull` y `@Min(1)` en `solicitudId`,
`@Min(1)` en `version`), el productor valida antes de publicar y cada
`@KafkaListener` recibe
el payload con `@Valid`. Para que `@Valid` se aplique de verdad,
`KafkaValidacionConfig` implementa `KafkaListenerConfigurer` y registra el
`Validator` de Spring Boot en el `KafkaListenerEndpointRegistrar`; sin ese
registro Spring Kafka no valida el payload. El constructor compacto de
`EventoSolicitudKafka` se mantiene como segunda barrera: si falta un campo
obligatorio, Jackson no puede construir el record y el mensaje termina en el DLT.

**Observabilidad**: los consumidores abren un contexto MDC por evento con
`correlationId`/`eventId`, `solicitudId`, tópico, partición y offset; el patrón
de log (`application.yml`/`application.properties`) imprime esos valores en cada
línea. El productor reabre el contexto dentro del callback asíncrono para que el
log del `send` también quede correlacionado. El `DltLogConsumer` usa la clave del
mensaje (o `topico-partition-offset`) como correlation ID cuando el payload no se
pudo deserializar.

Los consumidores envuelven el `JsonDeserializer` en un `ErrorHandlingDeserializer`
(programático en `analitica-service`, por propiedades en
`notificaciones-service`). Sin ese wrapper, un payload que ni siquiera es JSON
falla dentro de `poll()` y el contenedor reintenta la misma partición en un
bucle; con el wrapper, el registro queda marcado con el header
`springDeserializerExceptionValue`, el error handler lo clasifica como
`DeserializationException` no reintentable y lo publica en el DLT con los bytes
originales.

## 5. API de administración de Kafka (`admin-kafka-service`, puerto 8082)

### Tópicos

| Método | Ruta | Descripción |
|:-------|:-----|:------------|
| `GET` | `/topicos` | Lista tópicos con particiones, réplicas, ISR y configuración no-default. |
| `GET` | `/topicos/{nombre}` | Detalle; `404` si no existe. |
| `POST` | `/topicos` | Crea un tópico. Acepta `nombre`, `particiones`, `replicas`, `retencionMs`, `cleanupPolicy` (`delete`, `compact`, `compact,delete`) y `configuraciones` extra. |
| `PATCH` | `/topicos/{nombre}` | Aumenta particiones y/o cambia retención, cleanup o configuraciones. |
| `DELETE` | `/topicos/{nombre}` | Borra el tópico (`204`). |

### Consumer groups

| Método | Ruta | Descripción |
|:-------|:-----|:------------|
| `GET` | `/grupos` | Estado, miembros y lag total por grupo. |
| `GET` | `/grupos/{grupo}` | Detalle con lag por partición. |
| `DELETE` | `/grupos/{grupo}` | Borra un grupo inactivo (`409` si tiene miembros). |
| `POST` | `/grupos/{grupo}/reiniciar?punto=earliest\|latest` | Reinicia offsets para volver a consumir. |

Ejemplo de creación:

```bash
curl -X POST http://localhost:8082/topicos \
  -H "Content-Type: application/json" \
  -d '{
        "nombre": "pedidos.eventos",
        "particiones": 3,
        "replicas": 2,
        "retencionMs": 604800000,
        "cleanupPolicy": "delete",
        "configuraciones": { "min.insync.replicas": "1" }
      }'
```

## 6. Puesta en marcha local

```bash
# 1) Toda la infraestructura EP5 en un solo comando (Kafka + Kafka UI + Rabbit):
#    Zookeeper + 2 brokers (9092/9093), UI en http://localhost:8089 y
#    cluster RabbitMQ de 3 nodos (15672)
docker compose -f docker-compose.ep5.yml up -d

# 2) Microservicios
cd analitica-service && ./mvnw spring-boot:run      # 8084
cd admin-kafka-service && ./mvnw spring-boot:run    # 8082
cd backend && ./mvnw spring-boot:run                # 8080 (productor)
```

Verificación rápida:

```bash
./scripts/verificar-kafka.sh
```

El script lista tópicos, describe particiones e ISR, muestra los consumer
groups con su lag y publica un evento de prueba para confirmar que el flujo
completo avanza.

## 7. Pruebas automatizadas

| Módulo | Prueba | Qué demuestra |
|:-------|:-------|:--------------|
| backend | `SolicitudKafkaPublisherTest` | El publicador arma el evento y tolera Kafka caído. |
| notificaciones-service | `KafkaFanOutIntegrationTest` (`@EmbeddedKafka`) | Un evento alimenta a la vez a notificaciones y auditoría; un payload no-JSON y un DTO que viola Bean Validation llegan al DLT. |
| notificaciones-service | `IdempotenciaKafkaTest` | La deduplicación es por (ámbito, eventId). |
| analitica-service | `AnaliticaServiceTest` | Agregación por tipo/estado, deduplicación y publicación del snapshot. |
| admin-kafka-service | `TopicosControllerTest` (`@WebMvcTest`) | Validación (400), alta (201 + `Location`) y 404. |

```bash
cd notificaciones-service && ./mvnw test
cd ../analitica-service && ./mvnw test
cd ../admin-kafka-service && ./mvnw test
```

En Windows con JDK 25, agregar `-Dnet.bytebuddy.experimental=true`.

## 8. Límites conocidos (para la defensa)

- No hay *publisher confirms* ni patrón *outbox*: la publicación es
  best-effort y puede perderse un evento si el broker cae justo después del
  `send`. En producción se usaría una tabla outbox o transacciones.
- La idempotencia es en memoria (`IdempotenciaKafka`); se pierde al reiniciar.
  En producción iría en Redis o en una tabla con clave única.
- El DLT no tiene TTL de reproceso ni endpoint de *replay*; se inspecciona por
  log y por Kafka UI.
- El estado de analítica es en memoria: si se levantan varias instancias, cada
  una mantiene su propio agregado. Un sistema real usaría Kafka Streams,
  una tabla `KTable` o una base de datos.
- La API de administración no tiene autenticación (es una herramienta de
  operación para la demo).
- La rúbrica pide Angular; el frontend se mantiene en **React** por decisión
  del equipo (riesgo asumido y aceptado).
- La Kafka UI se publica en `:8089` porque `:8080` lo usa el backend local; el
  contenedor sigue escuchando en `8080` internamente.
- Backend y frontend viven en un monorepo. La separación en dos repositorios no
  cambia los contratos Kafka y se deja fuera del alcance de esta entrega.
