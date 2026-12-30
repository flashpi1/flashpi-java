# Flashpi para Java

SDK oficial de [Flashpi](https://flashpi.com.ec), la API de facturación electrónica del SRI de
Ecuador, para Java y Kotlin.

[English](https://github.com/flashpi1/flashpi-java/blob/main/README.en.md)

- Las 54 operaciones de la API: los seis comprobantes, documentos (XML, RIDE en PDF, correo),
  exportaciones de comprobantes en un ZIP, emisores con establecimientos, puntos de emisión y
  certificados .p12, webhooks y eventos.
- Modelos generados del documento OpenAPI de la API, con getters tipados y builders
  (`CreateInvoice.builder()`), enums y fechas de `java.time`: tu IDE conoce cada campo.
- Reintentos seguros: cada emisión lleva un `Idempotency-Key`, así que un reintento nunca emite
  dos veces.
- Excepciones tipadas (RFC 9457) con su `code`, los errores por campo y el `requestId`.
- Paginación automática con `for` y `Stream`.
- Verificación de firmas de webhooks (Standard Webhooks) para Spring Boot, servlets o cualquier
  framework.
- Java 11 o superior, y Kotlin. Una sola dependencia: Jackson 2 (`jackson-databind`, desde la
  2.13), la que ya traen Spring Boot 2.7 y 3. Con Spring Boot 4, que usa Jackson 3, el SDK trae su
  propio Jackson 2, que convive con él (ver [Spring Boot 4](#spring-boot-4)).

## Instalación

Maven:

```xml
<dependency>
  <groupId>ec.com.flashpi</groupId>
  <artifactId>flashpi-java</artifactId>
  <version>0.4.0</version> <!-- x-release-please-version -->
</dependency>
```

Gradle:

```kotlin
implementation("ec.com.flashpi:flashpi-java:0.4.0") // x-release-please-version
```

## Primeros pasos

Crea una clave de API en la [consola](https://flashpi.com.ec/app/) y guárdala en la variable de
entorno `FLASHPI_API_KEY`. Una clave `fp_test_` emite en el ambiente de pruebas del SRI; una
`fp_live_` emite comprobantes reales en producción.

```java
import ec.com.flashpi.Flashpi;
import ec.com.flashpi.models.CreateInvoice;
import ec.com.flashpi.models.Document;
import ec.com.flashpi.models.DocumentItem;
import ec.com.flashpi.models.DocumentOptions;
import ec.com.flashpi.models.DocumentParty;
import ec.com.flashpi.models.DocumentPayment;
import ec.com.flashpi.models.DocumentTax;
import ec.com.flashpi.models.IdType;
import ec.com.flashpi.models.PaymentMethod;
import ec.com.flashpi.models.TaxType;
import java.util.List;

// Lee FLASHPI_API_KEY; también puedes pasarla: new Flashpi("fp_test_...")
Flashpi flashpi = new Flashpi();

Document invoice =
    flashpi
        .invoices()
        .create(
            CreateInvoice.builder()
                .issuerId("<id del emisor demo o del tuyo>")
                .establishment("001")
                .emissionPoint("001")
                .customer(
                    DocumentParty.builder()
                        .idType(IdType.RUC)
                        .id("1760013210001")
                        .name("PRUEBAS SERVICIO DE RENTAS INTERNAS")
                        .address("Av. Amazonas y Villalengua, Quito")
                        .build())
                .items(
                    List.of(
                        DocumentItem.builder()
                            .code("P-001")
                            .description("Servicio de prueba")
                            .quantity("1")
                            .unitPrice("1.00")
                            .taxes(List.of(DocumentTax.builder().type(TaxType.VAT).rate("15").build()))
                            .build()))
                .payments(
                    List.of(DocumentPayment.builder().method(PaymentMethod.CASH).amount("1.15").build()))
                .options(DocumentOptions.builder().waitForAuthorization(true).build())
                .build());

System.out.println(invoice.getStatus() + " " + invoice.getAccessKey());
```

Los modelos están en `ec.com.flashpi.models` y usan los nombres de la API (`getAccessKey()`,
`issuerId(...)`). Los montos y cantidades son **textos** (`"1.15"`), nunca números, para no
perder decimales; las fechas son `LocalDate` y `OffsetDateTime`. Un valor que esta versión del SDK
aún no conoce se lee como `UNKNOWN` en los enums, y un campo nuevo queda en
`getAdditionalProperties()`.

El último pago puede ir sin `amount`: Flashpi le pone lo que los demás pagos dejan del total, como
en `DocumentPayment.builder().method(PaymentMethod.CASH).build()`. Con varios pagos, ninguno
puede ser cero (`zero_payment`). Más en [Totales](https://flashpi.com.ec/docs/documents/#totales).

Los modelos se leen y escriben con cualquier `ObjectMapper` de Jackson 2, sin módulos extra.

Con el **emisor demo** puedes emitir en pruebas sin subir un certificado: su id está en el
Resumen de la consola (hasta 50 comprobantes al día). Más en
[Sandbox y emisor demo](https://flashpi.com.ec/docs/sandbox/).

Un cliente es seguro entre hilos y mantiene un grupo de conexiones: crea uno y compártelo (por
ejemplo como un bean de Spring). Ciérralo con `flashpi.close()` o úsalo en un
`try (Flashpi flashpi = new Flashpi()) { ... }`.

## Kotlin

El mismo SDK sirve en Kotlin: los getters se leen como propiedades y los enums funcionan con
`when`.

```kotlin
import ec.com.flashpi.Flashpi
import ec.com.flashpi.models.CreateInvoice
import ec.com.flashpi.models.DocumentItem
import ec.com.flashpi.models.DocumentOptions
import ec.com.flashpi.models.DocumentParty
import ec.com.flashpi.models.DocumentPayment
import ec.com.flashpi.models.DocumentStatus
import ec.com.flashpi.models.DocumentTax
import ec.com.flashpi.models.IdType
import ec.com.flashpi.models.PaymentMethod
import ec.com.flashpi.models.TaxType

fun main() {
    Flashpi().use { flashpi ->
        val invoice = flashpi.invoices().create(
            CreateInvoice.builder()
                .issuerId(System.getenv("FLASHPI_ISSUER_ID"))
                .establishment("001")
                .emissionPoint("001")
                .customer(DocumentParty.builder().idType(IdType.FINAL_CONSUMER).build())
                .items(
                    listOf(
                        DocumentItem.builder()
                            .code("P-001")
                            .description("Servicio de prueba")
                            .quantity("1")
                            .unitPrice("1.00")
                            .taxes(listOf(DocumentTax.builder().type(TaxType.VAT).rate("15").build()))
                            .build(),
                    ),
                )
                .payments(listOf(DocumentPayment.builder().method(PaymentMethod.CASH).amount("1.15").build()))
                .options(DocumentOptions.builder().waitForAuthorization(true).build())
                .build(),
        )

        when (invoice.status) {
            DocumentStatus.AUTHORIZED -> println("Autorizada: ${invoice.accessKey}")
            DocumentStatus.REJECTED -> println("Rechazada: ${invoice.sriMessages}")
            else -> println("Estado: ${invoice.status}")
        }

        for (document in flashpi.documents().list()) {
            println(document.accessKey)
        }
    }
}
```

## Emitir comprobantes

| Comprobante           | Método                                         |
| --------------------- | ---------------------------------------------- |
| Factura               | `flashpi.invoices().create(body)`              |
| Nota de crédito       | `flashpi.creditNotes().create(body)`           |
| Nota de débito        | `flashpi.debitNotes().create(body)`            |
| Liquidación de compra | `flashpi.purchaseSettlements().create(body)`   |
| Guía de remisión      | `flashpi.waybills().create(body)`              |
| Retención             | `flashpi.withholdings().create(body)`          |

Todos devuelven el documento (`Document`). Por defecto la API responde enseguida con el estado
`PROCESSING` y el resultado del SRI llega por webhook. Con
`DocumentOptions.builder().waitForAuthorization(true)` la API espera la respuesta del SRI (15 s
por defecto, hasta 30 s con `waitTimeoutSeconds`) y devuelve `AUTHORIZED`, `REJECTED` o
`FAILED`; si el SRI tarda más, devuelve `PROCESSING` o `PENDING_SRI` y el documento sigue su
curso.

`flashpi.status().get()` no necesita clave de API y dice si los servicios web del SRI responden
en cada ambiente, que Flashpi revisa cada minuto: `OPERATIONAL`, `DEGRADED` (responden en 3
segundos o más), `OUTAGE` (fallaron dos revisiones seguidas; Flashpi guarda los comprobantes y
los reintenta) o `UNKNOWN` (sin una revisión reciente).

```java
import ec.com.flashpi.models.SriEnvironmentStatus;

SriEnvironmentStatus sri = flashpi.status().get().getSri().getProduction(); // getTest(): el ambiente de pruebas
System.out.println(sri.getStatus() + " desde " + sri.getSince() + ", " + sri.getLatencyMs() + " ms");
```

## Documentos

```java
import ec.com.flashpi.DocumentXml;
import ec.com.flashpi.models.Document;
import java.nio.file.Files;
import java.nio.file.Path;

Document document = flashpi.documents().get(invoice.getId());

DocumentXml xml = flashpi.documents().xml(invoice.getId()); // getKind(): AUTHORIZED cuando ya lo autorizó el SRI
byte[] pdf = flashpi.documents().pdf(invoice.getId()); // el RIDE
Files.write(Path.of(invoice.getAccessKey() + ".pdf"), pdf);

flashpi.documents().sendEmail(invoice.getId()); // envía RIDE y XML al correo del documento
```

## Exportaciones

Una exportación reúne en un ZIP los comprobantes de un emisor emitidos entre dos fechas: el XML
autorizado y el RIDE (PDF) de cada comprobante autorizado, más un `index.csv` con todos los
comprobantes de esas fechas, en cualquier estado. Las fechas son días del calendario de Ecuador,
ambas incluidas, de hasta un año y ninguna después de hoy. Una clave de pruebas exporta los
comprobantes de pruebas y una de producción, los de producción. Crearla pide una clave de lectura
y escritura; las exportaciones no usan créditos.

```java
import ec.com.flashpi.models.CreateExport;
import ec.com.flashpi.models.Export;
import java.time.LocalDate;

Export export =
    flashpi
        .exports()
        .create(
            CreateExport.builder()
                .issuerId(issuerId)
                .issueDateFrom(LocalDate.of(2026, 11, 1))
                .issueDateTo(LocalDate.of(2026, 11, 30))
                .build());
System.out.println(export.getId() + " " + export.getStatus()); // QUEUED
```

Flashpi arma el ZIP en segundo plano (`QUEUED`, luego `PROCESSING`). Para saber cuándo termina,
escucha los webhooks `export.completed` y `export.failed` (llegan como `ExportEvent`, con la
exportación en `getData()`) o consulta `flashpi.exports().get(exportId)` hasta que su estado sea
`COMPLETED` o `FAILED`. Cada emisor tiene a lo sumo una exportación en cola o en preparación por
ambiente: otra responde 409 `export_in_progress`. `flashpi.exports().list()` las lista de la más
reciente a la más antigua (filtra por emisor y estado con `ExportsListParams`).

Cuando está `COMPLETED`, `downloadLink()` te da un enlace al ZIP que funciona durante 5 minutos
(`getExpiresAt()`): pide uno nuevo cada vez que lo necesites, mientras el ZIP se guarde (7 días,
hasta el `getExpiresAt()` de la exportación; después, 410 `export_expired`). El SDK solo pide el
enlace: descarga el ZIP con cualquier cliente HTTP y **sin** el encabezado `Authorization`. El
enlace ya lleva su propia firma, el almacenamiento rechaza una segunda autenticación y tu clave de
API nunca debe salir hacia él.

```java
import ec.com.flashpi.models.ExportDownload;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Path;

ExportDownload link = flashpi.exports().downloadLink(exportId);
HttpResponse<Path> zip =
    HttpClient.newHttpClient()
        .send(
            HttpRequest.newBuilder(URI.create(link.getUrl())).build(), // sin Authorization
            HttpResponse.BodyHandlers.ofFile(Path.of(link.getFilename())));
if (zip.statusCode() != 200) {
  throw new IllegalStateException("El enlace ya no sirve: pide otro con downloadLink()");
}
```

## Listas y paginación

Una lista devuelve una página. Con `for` (o `stream()`) recorres todas las páginas, que se piden
a medida que avanzas:

```java
import ec.com.flashpi.Page;
import ec.com.flashpi.models.Document;
import ec.com.flashpi.models.DocumentStatus;
import ec.com.flashpi.models.DocumentsListParams;
import java.time.LocalDate;

DocumentsListParams authorized =
    DocumentsListParams.builder()
        .status(DocumentStatus.AUTHORIZED)
        .issueDateFrom(LocalDate.of(2026, 11, 1))
        .build();
for (Document document : flashpi.documents().list(authorized)) {
  System.out.println(document.getAccessKey());
}

Page<Document> page = flashpi.documents().list(DocumentsListParams.builder().limit(50).build());
System.out.println(page.getData().size()); // los documentos de esta página
if (page.hasNextPage()) {
  page = page.nextPage();
}
```

## Errores

Cada error de la API es una `ApiException`, con una subclase para cada estado HTTP frecuente;
todas son excepciones no verificadas. Decide según `getCode()`, que es estable y en inglés; el mensaje
sigue el idioma pedido.

```java
import ec.com.flashpi.exceptions.ApiException;
import ec.com.flashpi.exceptions.UnprocessableEntityException;
import ec.com.flashpi.models.FieldError;

try {
  flashpi.invoices().create(body);
} catch (UnprocessableEntityException error) {
  System.out.println(error.getCode()); // "validation_failed", "total_mismatch", ...
  for (FieldError field : error.getErrors()) {
    System.out.println(field.getField() + ": " + field.getMessage());
  }
  throw error;
} catch (ApiException error) {
  // Comparte getRequestId() con soporte.
  System.out.println(error.getStatus() + " " + error.getCode() + " " + error.getRequestId());
  throw error;
}
```

| Clase                          | Estado | Ejemplos de `code`                                                                             |
| ------------------------------ | ------ | ---------------------------------------------------------------------------------------------- |
| `BadRequestException`          | 400    | `malformed_json`, `invalid_idempotency_key`                                                    |
| `AuthenticationException`      | 401    | `authentication_required`, `invalid_api_key`                                                   |
| `PermissionDeniedException`    | 403    | `key_read_only`, `key_scope_mismatch`, `ip_not_allowed`, `live_key_required`, `credits_frozen` |
| `NotFoundException`            | 404    | `not_found`                                                                                    |
| `ConflictException`            | 409    | `sequential_already_used`, `certificate_required`, `certificate_in_use`, `export_in_progress`  |
| `UnprocessableEntityException` | 422    | `validation_failed`, `total_mismatch`                                                          |
| `RateLimitException`           | 429    | `demo_issuer_quota_exceeded`, `account_email_limit_reached`                                    |
| `InternalServerException`      | 5xx    | `internal_error`, `demo_issuer_unavailable`                                                    |
| `ApiException`                 | otros  | `insufficient_credits` (402), `export_expired` (410), `payload_too_large` (413)                |
| `ApiConnectionException`       | —      | sin respuesta (red); `ApiTimeoutException` si se agotó el plazo                                |

Todas están en `ec.com.flashpi.exceptions` y derivan de `FlashpiException`. Algunos errores traen
datos extra en `getProblem()`, por ejemplo `getDocumentId()`, `getLimit()`, `getResetsAt()` o
`getRideStatus()`. Para recibir los mensajes en español:
`Flashpi.builder().language(Language.ES).build()`.

Al emitir, un 409 `certificate_required`, `certificate_expired`, `certificate_not_yet_valid`,
`certificate_blocked` o `certificate_revoked` significa que el emisor no tiene un certificado que
pueda firmar en el modo de la clave (ninguno aceptado, o el motivo del más reciente): no se crea
nada ni se usa un secuencial, así que vuelve a emitir cuando haya uno. No se reintenta.

Un 422 `validation_failed` también lista en `getErrors()` las reglas del SRI que la API revisa al
emitir, por ejemplo `final_consumer_limit_exceeded` (una factura a consumidor final de más de
USD 50,00, IVA incluido) y, en una nota de crédito sobre una factura que emitiste con Flashpi,
`modified_document_not_authorized`, `date_mismatch`, `final_consumer_invoice` y
`credit_exceeds_invoice`. El mensaje dice el límite, la fecha, el estado o el saldo disponible.

## Reintentos e idempotencia

El SDK reintenta hasta 2 veces, con espera creciente, los errores de red, los tiempos agotados y
las respuestas 408, 429 y 5xx (salvo 501 y `demo_issuer_unavailable`). Si la respuesta pide esperar
más de 60 s (`Retry-After`), no reintenta y lanza el error. Cada POST lleva un `Idempotency-Key`
que se repite en sus reintentos, así que la API nunca emite dos veces:

- Si un reintento descubre que el primer intento sí creó el documento, el SDK devuelve ese
  documento.
- Si el primer intento sigue en curso en la API (por ejemplo, se cortó la conexión mientras
  esperaba al SRI), el SDK espera a que termine con la misma clave, sin gastar reintentos, mientras
  no haya pasado el `timeout` desde el inicio de la llamada; después siguen los reintentos normales.

Para usar tu propia clave (por ejemplo el id de tu pedido), pásala en las opciones de la llamada:

```java
import ec.com.flashpi.RequestOptions;

flashpi
    .invoices()
    .create(body, RequestOptions.builder().idempotencyKey("pedido-" + order.getId()).build());
```

Si una emisión falla igual, el error (una `FlashpiException`) trae la clave que usó en
`getIdempotencyKey()`. Reintentar con esa clave nunca emite un segundo documento: dentro de 24
horas la API devuelve la primera respuesta; después (o si la API perdió el primer intento), la
llamada falla con un 422 `idempotency_key_reused` cuyo `getProblem().getDocumentId()` es el
documento que ya existe (léelo con `flashpi.documents().get(...)`).

```java
import ec.com.flashpi.exceptions.FlashpiException;

try {
  flashpi.invoices().create(body);
} catch (FlashpiException error) {
  if (error.getIdempotencyKey() != null) {
    saveForRetry(body, error.getIdempotencyKey()); // tu cola de reintentos
  }
  throw error;
}
```

Si interrumpes el hilo de una llamada, el SDK deja de esperar, lanza una `FlashpiException` con
la clave y deja marcado el hilo como interrumpido.

Los límites diarios (como la cuota del emisor demo) no se reintentan: se lanzan como
`RateLimitException` con `getRetryAfter()`.

Tampoco se reintentan un 402 `insufficient_credits` (la cuenta no tiene créditos para un
documento live; los documentos de prueba siguen gratis) ni un 403 `credits_frozen` (los créditos de
la cuenta están retenidos mientras Flashpi revisa un pago; escribe a soporte@flashpi.com.ec).

## Webhooks

Verifica cada webhook con el cuerpo **tal cual llegó** (sin parsear) y el secreto `whsec_` del
endpoint. `Webhooks` no necesita clave de API (también está en `flashpi.webhooks()`), no hace
E/S y es seguro entre hilos.

Con Spring Boot:

```java
import ec.com.flashpi.Webhooks;
import ec.com.flashpi.exceptions.WebhookVerificationException;
import ec.com.flashpi.models.DocumentEvent;
import ec.com.flashpi.models.DocumentEventType;
import ec.com.flashpi.models.WebhookEndpointVerificationEvent;
import ec.com.flashpi.models.WebhookEvent;
import java.util.Map;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RestController;

@RestController
class FlashpiWebhookController {
  private final Webhooks webhooks = new Webhooks();
  private final String secret = System.getenv("FLASHPI_WEBHOOK_SECRET");

  @PostMapping("/webhooks/flashpi")
  ResponseEntity<?> receive(@RequestBody byte[] body, @RequestHeader Map<String, String> headers) {
    WebhookEvent event;
    try {
      event = webhooks.unwrap(body, headers, secret);
    } catch (WebhookVerificationException error) {
      return ResponseEntity.badRequest().build();
    }

    if (event instanceof WebhookEndpointVerificationEvent) {
      // La activación del endpoint: responde el desafío.
      String challenge = ((WebhookEndpointVerificationEvent) event).getData().getChallenge();
      return ResponseEntity.ok(Map.of("challenge", challenge));
    }
    if (event instanceof DocumentEvent) {
      DocumentEvent document = (DocumentEvent) event; // getData() es el documento (null en modo thin)
      if (document.getType() == DocumentEventType.INVOICE_AUTHORIZED) {
        System.out.println("Autorizada " + document.getData().getAccessKey());
      } else if (document.getType() == DocumentEventType.INVOICE_REJECTED) {
        System.out.println("Rechazada " + document.getData().getSriMessages());
      }
    }
    return ResponseEntity.noContent().build();
  }
}
```

Con un servlet, pasa los encabezados como `request::getHeader`:
`webhooks.unwrap(body, request::getHeader, secret)`; con el `HttpHeaders` de Spring,
`headers::getFirst`. Los encabezados también pueden ser cualquier `Map` con valores de texto o
listas de textos.

Guarda el `getId()` del evento y descarta los repetidos: un evento puede llegar más de una vez.
Durante una rotación del secreto, Flashpi firma con el nuevo y el anterior, así que cualquiera de
los dos sirve. Los eventos de certificados (también `certificate.deleted`,
`certificate.expiring` y `certificate.expired`) llegan como `CertificateEvent` y los de
exportaciones (`export.completed`, `export.failed`) como `ExportEvent`. Un evento de un tipo que
esta versión del SDK aún no conoce llega como `EventThin`. Si el endpoint usa el modo `thin` (sin
`data`), pide el evento completo con `flashpi.events().get(event.getId())`.

## Emisores y certificados

Estas operaciones necesitan una clave de toda la cuenta con acceso de lectura y escritura. Cuando
el emisor ya tiene comprobantes de producción, cambiarlo (también sus establecimientos y puntos
de emisión) o renovar su firma pide una clave `fp_live_`: con una `fp_test_` la API responde 403
`live_key_required`.

Un emisor nace de su firma electrónica (.p12): Flashpi la verifica, lee el RUC y consulta al SRI,
y te devuelve un `prefill` con lo que encontró para que armes el emisor.

```java
import ec.com.flashpi.CertificateUpload;
import ec.com.flashpi.models.CompleteIssuerOnboarding;
import ec.com.flashpi.models.CompletedIssuerOnboarding;
import ec.com.flashpi.models.Establishment;
import ec.com.flashpi.models.IssuerOnboarding;
import ec.com.flashpi.models.IssuerOnboardingPrefill;
import ec.com.flashpi.models.IssuerOnboardingPrefillTaxProfile;
import ec.com.flashpi.models.IssuerOnboardingPrefillTaxProfileRimpeRegime;
import ec.com.flashpi.models.IssuerOnboardingStatus;
import ec.com.flashpi.models.IssuerTaxProfileInput;
import ec.com.flashpi.models.RimpeRegime;
import java.nio.file.Path;

IssuerOnboarding onboarding =
    flashpi
        .issuerOnboardings()
        .create(
            CertificateUpload.builder()
                .file(Path.of("firma.p12"))
                .password(System.getenv("P12_PASSWORD"))
                .build());
while (onboarding.getStatus() == IssuerOnboardingStatus.VERIFYING) {
  Thread.sleep(2_000);
  onboarding = flashpi.issuerOnboardings().get(onboarding.getId());
}
if (onboarding.getStatus() != IssuerOnboardingStatus.READY) {
  throw new IllegalStateException(
      onboarding.getRejection() != null
          ? onboarding.getRejection().getMessage()
          : onboarding.getStatus().toString());
}

CompletedIssuerOnboarding completed;
if (onboarding.getExistingIssuer() != null) {
  // Ya tienes ese RUC: el certificado se agrega a ese emisor (una renovación).
  completed = flashpi.issuerOnboardings().complete(onboarding.getId());
} else {
  // Un RUC nuevo: tú confirmas los datos del emisor, partiendo del prefill.
  IssuerOnboardingPrefill prefill = onboarding.getPrefill();
  IssuerOnboardingPrefillTaxProfile tax = prefill.getTaxProfile();
  IssuerOnboardingPrefillTaxProfileRimpeRegime regime = tax.getRimpeRegime();
  completed =
      flashpi
          .issuerOnboardings()
          .complete(
              onboarding.getId(),
              CompleteIssuerOnboarding.builder()
                  .legalName(prefill.getLegalName() != null ? prefill.getLegalName() : "MI EMPRESA S.A.")
                  .headOfficeAddress(
                      prefill.getHeadOfficeAddress() != null
                          ? prefill.getHeadOfficeAddress()
                          : "Av. Amazonas N24-100, Quito")
                  .taxProfile(
                      IssuerTaxProfileInput.builder()
                          .keepsAccounting(Boolean.TRUE.equals(tax.getKeepsAccounting()))
                          // Si es contribuyente especial o agente de retención, agrega sus resoluciones.
                          .rimpeRegime(
                              regime == null || regime == IssuerOnboardingPrefillTaxProfileRimpeRegime.GENERAL
                                  ? null
                                  : RimpeRegime.fromValue(regime.value()))
                          .build())
                  // Si onboarding.getRucNeedsConfirmation() es true, envía también ruc(...).
                  .build());
}

for (Establishment establishment :
    flashpi.issuers().establishments().list(completed.getIssuer().getId())) {
  System.out.println(establishment.getCode());
}
```

Cuando está `READY`, `onboarding.getCertificate().getHolder()` dice de quién es la firma: muestra
`getCompanyName()` como la empresa (null para una persona natural) y `getJobTitle()` como el cargo
del titular. `getOrganization()` es el O tal como lo trae el certificado, donde algunas entidades
de certificación ponen su propio nombre.

El .p12 puede venir de un `Path`, de un `InputStream` o de sus bytes, de hasta 1 MiB; el SDK lo
lee una vez y lo reenvía igual en cada reintento.

Para **renovar la firma** de un emisor, para pruebas y producción a la vez, repite el mismo
flujo con el .p12 nuevo: Flashpi reconoce el RUC (`getExistingIssuer()`) y `complete()` sin datos
agrega el certificado. En cambio, `flashpi.issuers().certificates().upload(issuerId, upload)`
sube un certificado solo para el modo de la clave que usas (pruebas o producción).

Para **pedirle la firma a su titular** (un trabajador, un cliente) sin que el .p12 ni la contraseña
pasen por tus servidores, crea un enlace del emisor y compártelo:

```java
import ec.com.flashpi.models.CertificateUploadLink;

CertificateUploadLink link = flashpi.issuers().certificateUploadLinks().create(issuerId);
System.out.println(link.getUrl()); // compártelo: solo viene en esta respuesta
```

Esa persona sube su firma en una página de Flashpi, sin crear un usuario, y acepta una autorización
que puedes leer después en `getAuthorization()`. El enlace dura 7 días, sirve para una firma del
RUC de ese emisor, en el modo de tu clave, y crear otro anula el anterior. Flashpi no guarda la
dirección: `getUrl()` es null en `get()` y `list()`, y también si se perdió la respuesta y el SDK
reintentó. En ese caso, crea otro enlace. `certificateUploadLinks().get(issuerId, linkId)` te dice
en qué estado va, y `revoke(issuerId, linkId)` lo anula. Cuando se acepta la firma recibes
`certificate.verified` o `certificate.pending`.

Flashpi te avisa antes de que **venza una firma**: el evento `certificate.expiring` llega 30 y 7
días antes, y `certificate.expired` cuando vence. `getData().getValidUntil()` es la fecha. No hay
aviso si el emisor ya tiene otra firma que dura más.

Un certificado aceptado trae en `getWarnings()` lo que conviene corregir aunque no le impide
firmar: un certificado de pruebas que no es del RUC del emisor se acepta con `ruc_mismatch` y
firma solo comprobantes de prueba.

Para **eliminar un certificado**, como una firma que reemplazaste o una que subiste por error, usa
`delete`: Flashpi borra de inmediato el .p12 y su contraseña, y el certificado no vuelve a firmar
(mientras no se acepte otro, emitir responde 409 `certificate_required` sin crear el comprobante, y
uno creado antes que aún no se firmó termina `FAILED` con ese código, así que sube primero la firma
nueva). Devuelve el certificado con estado `DELETED` y su `getDeletedAt()`: sus datos públicos se
conservan para que los comprobantes que firmó sigan siendo explicables, y por eso un emisor que tuvo
un certificado no se puede eliminar. Flashpi genera el evento `certificate.deleted`.

```java
import ec.com.flashpi.models.Certificate;

Certificate deleted = flashpi.issuers().certificates().delete(issuerId, certificateId);
System.out.println(deleted.getStatus() + " " + deleted.getDeletedAt()); // DELETED y cuándo
```

Mientras se firman comprobantes con él o mientras sigue `PROCESSING`, la API responde 409
`certificate_in_use`: inténtalo en unos minutos. Un certificado del onboarding sirve a pruebas y
producción (`getAllModes()`): si el emisor ya tiene comprobantes de producción, eliminarlo pide una
clave `fp_live_` (403 `live_key_required`). Un 503 `service_unavailable` significa que el
certificado ya quedó eliminado pero falta borrar su .p12: el SDK lo reintenta, y volver a llamar a
`delete` lo termina. Eliminar un certificado ya eliminado no cambia nada.

## Opciones

```java
import ec.com.flashpi.Flashpi;
import ec.com.flashpi.Language;
import java.time.Duration;

Flashpi flashpi =
    Flashpi.builder()
        .apiKey(System.getenv("FLASHPI_API_KEY")) // por defecto, la variable FLASHPI_API_KEY
        .language(Language.ES) // idioma de los mensajes: EN (por defecto) o ES
        .timeout(Duration.ofSeconds(60)) // por intento (con waitForAuthorization, al menos la espera + 15 s)
        .maxRetries(2) // 0 desactiva los reintentos
        .build();
```

Cada método acepta además, como último argumento, opciones de esa petición: `idempotencyKey`,
`timeout`, `maxRetries`, `language`, `correlationId` (tu propio id, que Flashpi registra) y
encabezados extra (solo ASCII).

```java
import ec.com.flashpi.Language;
import ec.com.flashpi.RequestOptions;
import ec.com.flashpi.models.Document;
import java.time.Duration;

Document document =
    flashpi
        .documents()
        .get(
            documentId,
            RequestOptions.builder()
                .timeout(Duration.ofSeconds(10))
                .language(Language.ES)
                .correlationId("pedido-42")
                .build());
```

Para ver la respuesta HTTP y el id de la petición, llama al método a través de `withResponse()`:

```java
import ec.com.flashpi.ApiResponse;
import ec.com.flashpi.models.Document;

ApiResponse<Document> result = flashpi.documents().withResponse().get(documentId);
System.out.println(result.getData().getStatus() + " " + result.getStatusCode() + " " + result.getRequestId());
```

Para enviar las peticiones con tu propio `java.net.http.HttpClient` (un proxy, otro
`SSLContext`, tu executor), pásalo en `httpClient(...)`: no debe seguir redirecciones, y tú lo
cierras.

```java
import ec.com.flashpi.Flashpi;
import java.net.InetSocketAddress;
import java.net.ProxySelector;
import java.net.http.HttpClient;

Flashpi flashpi =
    Flashpi.builder()
        .httpClient(
            HttpClient.newBuilder()
                .proxy(ProxySelector.of(new InetSocketAddress("proxy.interno", 3128)))
                .followRedirects(HttpClient.Redirect.NEVER)
                .build())
        .build();
```

## Spring Boot 4

El SDK funciona con Spring Boot 2.7, 3 y 4. Spring Boot 4 usa Jackson 3, cuyo `ObjectMapper` no
conoce los modelos del SDK (están hechos para Jackson 2): no recibas un modelo como `@RequestBody`
ni lo devuelvas tal cual desde un controlador. Conviértelo con un `ObjectMapper` de Jackson 2
(`new ObjectMapper().writeValueAsString(document)`), o activa el soporte de Jackson 2 de Spring
Boot 4 (`spring-boot-jackson2`).

## Solo en el servidor

Tu clave de API es secreta: usa el SDK en tus servidores, nunca en una app de Android ni en
código que corre en los dispositivos de tus usuarios. `flashpi.toString()` muestra el ambiente y
la URL, nunca la clave, y ninguna excepción la incluye.

## Licencia

[MIT](https://github.com/flashpi1/flashpi-java/blob/main/LICENSE) © 2026 SIGNIADIGITAL S.A.
