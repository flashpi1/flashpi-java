# Flashpi for Java

The official SDK of [Flashpi](https://flashpi.com.ec), the electronic invoicing API for Ecuador's
SRI, for Java and Kotlin.

[Español](https://github.com/flashpi1/flashpi-java/blob/main/README.md)

- The API's 54 operations: the six document types, documents (XML, RIDE PDF, email), document
  exports in a ZIP, issuers with their establishments, emission points and .p12 certificates,
  webhooks and events.
- Models generated from the API's OpenAPI document, with typed getters and builders
  (`CreateInvoice.builder()`), enums and `java.time` dates: your IDE knows every field.
- Safe retries: every document you issue carries an `Idempotency-Key`, so a retry never issues it
  twice.
- Typed exceptions (RFC 9457) with their `code`, field errors and `requestId`.
- Automatic pagination with `for` and `Stream`.
- Webhook signature verification (Standard Webhooks) for Spring Boot, servlets or any framework.
- Java 11 or later, and Kotlin. One dependency: Jackson 2 (`jackson-databind`, 2.13 or later),
  which Spring Boot 2.7 and 3 already bring. With Spring Boot 4, which uses Jackson 3, the SDK
  brings its own Jackson 2, which lives alongside it (see [Spring Boot 4](#spring-boot-4)).

## Installation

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

## Getting started

Create an API key in the [console](https://flashpi.com.ec/app/) and keep it in the
`FLASHPI_API_KEY` environment variable. An `fp_test_` key issues in the SRI test environment
(pruebas); an `fp_live_` key issues real documents in production.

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

// Reads FLASHPI_API_KEY; you can also pass it: new Flashpi("fp_test_...")
Flashpi flashpi = new Flashpi();

Document invoice =
    flashpi
        .invoices()
        .create(
            CreateInvoice.builder()
                .issuerId("<the demo issuer's id, or yours>")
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
                            .description("Test service")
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

The models are in `ec.com.flashpi.models` and use the API's names (`getAccessKey()`,
`issuerId(...)`). Amounts and quantities are **strings** (`"1.15"`), never numbers, so no precision
is lost; dates are `LocalDate` and `OffsetDateTime`. A value this version of the SDK does not know
yet reads as `UNKNOWN` in the enums, and a new field is kept in `getAdditionalProperties()`.

The last payment may leave out `amount`: Flashpi gives it what the other payments leave of the
total, as in `DocumentPayment.builder().method(PaymentMethod.CASH).build()`. With several
payments, none can be zero (`zero_payment`). See
[Totals](https://flashpi.com.ec/docs/en/documents/#totals).

The models are read and written by any Jackson 2 `ObjectMapper`, with no extra module.

With the **demo issuer** you can issue in test mode without uploading a certificate: its id is on
the console's Overview (up to 50 documents a day). More in
[Sandbox and demo issuer](https://flashpi.com.ec/docs/sandbox/).

A client is thread-safe and keeps a pool of connections: create one and share it (for example as
a Spring bean). Close it with `flashpi.close()` or use it in a
`try (Flashpi flashpi = new Flashpi()) { ... }`.

## Kotlin

The same SDK works from Kotlin: getters read as properties and enums work with `when`.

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
                            .description("Test service")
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
            DocumentStatus.AUTHORIZED -> println("Authorized: ${invoice.accessKey}")
            DocumentStatus.REJECTED -> println("Rejected: ${invoice.sriMessages}")
            else -> println("Status: ${invoice.status}")
        }

        for (document in flashpi.documents().list()) {
            println(document.accessKey)
        }
    }
}
```

## Issuing documents

| Document                                     | Method                                       |
| -------------------------------------------- | -------------------------------------------- |
| Invoice (factura)                            | `flashpi.invoices().create(body)`            |
| Credit note (nota de crédito)                | `flashpi.creditNotes().create(body)`         |
| Debit note (nota de débito)                  | `flashpi.debitNotes().create(body)`          |
| Purchase settlement (liquidación de compra)  | `flashpi.purchaseSettlements().create(body)` |
| Waybill (guía de remisión)                   | `flashpi.waybills().create(body)`            |
| Withholding receipt (retención)              | `flashpi.withholdings().create(body)`        |

All of them return the document (`Document`). By default the API answers right away with the
status `PROCESSING`, and the SRI's outcome arrives by webhook. With
`DocumentOptions.builder().waitForAuthorization(true)` the API waits for the SRI (15 s by
default, up to 30 s with `waitTimeoutSeconds`) and returns `AUTHORIZED`, `REJECTED` or `FAILED`;
if the SRI takes longer, it returns `PROCESSING` or `PENDING_SRI` and processing continues in the
background.

`flashpi.status().get()` needs no API key and tells whether the SRI's web services answer in each
environment, which Flashpi checks every minute: `OPERATIONAL`, `DEGRADED` (they answer in 3
seconds or more), `OUTAGE` (two checks in a row failed; Flashpi keeps the documents and retries
them) or `UNKNOWN` (no recent check).

```java
import ec.com.flashpi.models.SriEnvironmentStatus;

SriEnvironmentStatus sri = flashpi.status().get().getSri().getProduction(); // getTest(): the test environment
System.out.println(sri.getStatus() + " since " + sri.getSince() + ", " + sri.getLatencyMs() + " ms");
```

## Documents

```java
import ec.com.flashpi.DocumentXml;
import ec.com.flashpi.models.Document;
import java.nio.file.Files;
import java.nio.file.Path;

Document document = flashpi.documents().get(invoice.getId());

DocumentXml xml = flashpi.documents().xml(invoice.getId()); // getKind(): AUTHORIZED once the SRI authorized it
byte[] pdf = flashpi.documents().pdf(invoice.getId()); // the RIDE
Files.write(Path.of(invoice.getAccessKey() + ".pdf"), pdf);

flashpi.documents().sendEmail(invoice.getId()); // emails the RIDE and the XML to the document's address
```

## Exports

An export gathers in one ZIP an issuer's documents issued between two dates: the authorized XML
and the RIDE (PDF) of each authorized document, plus an `index.csv` of every document of those
dates, in any status. The dates are Ecuador calendar dates, both inclusive, at most one year apart
and none after today. A test key exports test documents and a live key live ones. Creating one
needs a read and write key; exports use no credits.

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

Flashpi builds the ZIP in the background (`QUEUED`, then `PROCESSING`). To know when it is done,
listen to the `export.completed` and `export.failed` webhooks (they arrive as `ExportEvent`, with
the export in `getData()`) or call `flashpi.exports().get(exportId)` until its status is
`COMPLETED` or `FAILED`. Each issuer has at most one export queued or being built per mode: another
one is answered 409 `export_in_progress`. `flashpi.exports().list()` lists them, newest first
(filter by issuer and status with `ExportsListParams`).

Once it is `COMPLETED`, `downloadLink()` gives you a link to the ZIP that works for 5 minutes
(`getExpiresAt()`): ask for a new one whenever you need it, while the ZIP is kept (7 days, until
the export's `getExpiresAt()`; afterwards, 410 `export_expired`). The SDK only asks for the link:
download the ZIP with any HTTP client and **without** the `Authorization` header. The link carries
its own signature, the storage refuses a second kind of authentication, and your API key must never
go to it.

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
            HttpRequest.newBuilder(URI.create(link.getUrl())).build(), // no Authorization
            HttpResponse.BodyHandlers.ofFile(Path.of(link.getFilename())));
if (zip.statusCode() != 200) {
  throw new IllegalStateException("The link no longer works: ask for another with downloadLink()");
}
```

## Lists and pagination

A list returns a page. A `for` loop (or `stream()`) walks every page, fetching them as you go:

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
System.out.println(page.getData().size()); // the documents of this page
if (page.hasNextPage()) {
  page = page.nextPage();
}
```

## Errors

Every API error is an `ApiException`, with a subclass for each common HTTP status; all of them are
unchecked exceptions. Branch on `getCode()`, which is stable and in English; the message follows the
requested language.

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
  // Share getRequestId() with support.
  System.out.println(error.getStatus() + " " + error.getCode() + " " + error.getRequestId());
  throw error;
}
```

| Class                          | Status | Examples of `code`                                                                             |
| ------------------------------ | ------ | ---------------------------------------------------------------------------------------------- |
| `BadRequestException`          | 400    | `malformed_json`, `invalid_idempotency_key`                                                    |
| `AuthenticationException`      | 401    | `authentication_required`, `invalid_api_key`                                                   |
| `PermissionDeniedException`    | 403    | `key_read_only`, `key_scope_mismatch`, `ip_not_allowed`, `live_key_required`, `credits_frozen` |
| `NotFoundException`            | 404    | `not_found`                                                                                    |
| `ConflictException`            | 409    | `sequential_already_used`, `certificate_required`, `certificate_in_use`, `export_in_progress`  |
| `UnprocessableEntityException` | 422    | `validation_failed`, `total_mismatch`                                                          |
| `RateLimitException`           | 429    | `demo_issuer_quota_exceeded`, `account_email_limit_reached`                                    |
| `InternalServerException`      | 5xx    | `internal_error`, `demo_issuer_unavailable`                                                    |
| `ApiException`                 | others | `insufficient_credits` (402), `export_expired` (410), `payload_too_large` (413)                |
| `ApiConnectionException`       | —      | no answer (network); `ApiTimeoutException` when it timed out                                   |

All of them are in `ec.com.flashpi.exceptions` and extend `FlashpiException`. Some errors carry
extra data in `getProblem()`, for example `getDocumentId()`, `getLimit()`, `getResetsAt()` or
`getRideStatus()`. For messages in Spanish: `Flashpi.builder().language(Language.ES).build()`.

When issuing, a 409 `certificate_required`, `certificate_expired`, `certificate_not_yet_valid`,
`certificate_blocked` or `certificate_revoked` means the issuer has no certificate that can sign in
the mode of the key (none accepted, or the reason of the newest one): nothing is created and no
sequential is used, so issue again once one can sign. It is not retried.

A 422 `validation_failed` also lists in `getErrors()` the SRI rules the API checks at issue, for
example `final_consumer_limit_exceeded` (an invoice to a final consumer above USD 50.00, VAT
included) and, on a credit note for an invoice you issued with Flashpi,
`modified_document_not_authorized`, `date_mismatch`, `final_consumer_invoice` and
`credit_exceeds_invoice`. The message gives the limit, the date, the status or the amount still
available.

## Retries and idempotency

The SDK retries network errors, timeouts and 408, 429 and 5xx answers (except 501 and
`demo_issuer_unavailable`) up to 2 times, with exponential backoff. When an answer asks to wait more
than 60 s (`Retry-After`), it is not retried but thrown. Every POST carries an `Idempotency-Key`
that its retries repeat, so the API never issues twice:

- When a retry finds that the first attempt did create the document, the SDK returns that
  document.
- When the first attempt is still running on the API (for example, the connection dropped while
  it waited for the SRI), the SDK waits for it with the same key, without spending retries, while
  less than the `timeout` has passed since the call started; after that the normal retries apply.

To use your own key (for example your order's id), pass it in the call's options:

```java
import ec.com.flashpi.RequestOptions;

flashpi
    .invoices()
    .create(body, RequestOptions.builder().idempotencyKey("order-" + order.getId()).build());
```

If issuing still fails, the error (a `FlashpiException`) carries the key it used in
`getIdempotencyKey()`. Trying again with that key never issues a second document: within 24 hours
the API returns the first answer; after that (or if the API lost the first attempt), the call
fails with a 422 `idempotency_key_reused` whose `getProblem().getDocumentId()` is the document
that already exists (read it with `flashpi.documents().get(...)`).

```java
import ec.com.flashpi.exceptions.FlashpiException;

try {
  flashpi.invoices().create(body);
} catch (FlashpiException error) {
  if (error.getIdempotencyKey() != null) {
    saveForRetry(body, error.getIdempotencyKey()); // your retry queue
  }
  throw error;
}
```

If you interrupt a call's thread, the SDK stops waiting, throws a `FlashpiException` with the key
and preserves the thread's interrupted status.

Daily limits (such as the demo issuer's quota) are not retried: they are thrown as
`RateLimitException` with `getRetryAfter()`.

A 402 `insufficient_credits` (the account has no credits left for a live document; test
documents stay free) and a 403 `credits_frozen` (the account's credits are on hold while Flashpi
reviews a payment; contact soporte@flashpi.com.ec) are not retried either.

## Webhooks

Verify every webhook with the body **exactly as it arrived** (not parsed) and the endpoint's
`whsec_` secret. `Webhooks` needs no API key (it is also `flashpi.webhooks()`), does no I/O and is
thread-safe.

With Spring Boot:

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
      // The endpoint's activation: answer the challenge.
      String challenge = ((WebhookEndpointVerificationEvent) event).getData().getChallenge();
      return ResponseEntity.ok(Map.of("challenge", challenge));
    }
    if (event instanceof DocumentEvent) {
      DocumentEvent document = (DocumentEvent) event; // getData() is the document (null in thin mode)
      if (document.getType() == DocumentEventType.INVOICE_AUTHORIZED) {
        System.out.println("Authorized " + document.getData().getAccessKey());
      } else if (document.getType() == DocumentEventType.INVOICE_REJECTED) {
        System.out.println("Rejected " + document.getData().getSriMessages());
      }
    }
    return ResponseEntity.noContent().build();
  }
}
```

With a servlet, pass the headers as `request::getHeader`:
`webhooks.unwrap(body, request::getHeader, secret)`; with Spring's `HttpHeaders`,
`headers::getFirst`. The headers can also be any `Map` whose values are text or lists of text.

Keep the event's `getId()` and drop repeats: an event can arrive more than once. During a secret
rotation Flashpi signs with the new secret and the previous one, so either works. Certificate
events (`certificate.deleted`, `certificate.expiring` and `certificate.expired` too) arrive as
`CertificateEvent` and export events (`export.completed`, `export.failed`) as `ExportEvent`. An
event of a type this version of the SDK does not know yet arrives as an `EventThin`. If the endpoint
uses the `thin` mode (no `data`), fetch the whole event with
`flashpi.events().get(event.getId())`.

## Issuers and certificates

These operations need an account-scoped key with read and write access. Once the issuer has live
documents, changing it (its establishments and emission points too) or renewing its signature
needs an `fp_live_` key: with an `fp_test_` one the API answers 403 `live_key_required`.

An issuer starts from its electronic signature (.p12): Flashpi checks it, reads the RUC and asks
the SRI, and gives you a `prefill` with what it found so you can build the issuer.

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
  // You already have that RUC: the certificate is added to that issuer (a renewal).
  completed = flashpi.issuerOnboardings().complete(onboarding.getId());
} else {
  // A new RUC: you confirm the issuer's data, starting from the prefill.
  IssuerOnboardingPrefill prefill = onboarding.getPrefill();
  IssuerOnboardingPrefillTaxProfile tax = prefill.getTaxProfile();
  IssuerOnboardingPrefillTaxProfileRimpeRegime regime = tax.getRimpeRegime();
  completed =
      flashpi
          .issuerOnboardings()
          .complete(
              onboarding.getId(),
              CompleteIssuerOnboarding.builder()
                  .legalName(prefill.getLegalName() != null ? prefill.getLegalName() : "MY COMPANY S.A.")
                  .headOfficeAddress(
                      prefill.getHeadOfficeAddress() != null
                          ? prefill.getHeadOfficeAddress()
                          : "Av. Amazonas N24-100, Quito")
                  .taxProfile(
                      IssuerTaxProfileInput.builder()
                          .keepsAccounting(Boolean.TRUE.equals(tax.getKeepsAccounting()))
                          // For a special taxpayer or a withholding agent, add its resolutions.
                          .rimpeRegime(
                              regime == null || regime == IssuerOnboardingPrefillTaxProfileRimpeRegime.GENERAL
                                  ? null
                                  : RimpeRegime.fromValue(regime.value()))
                          .build())
                  // If onboarding.getRucNeedsConfirmation() is true, send ruc(...) too.
                  .build());
}

for (Establishment establishment :
    flashpi.issuers().establishments().list(completed.getIssuer().getId())) {
  System.out.println(establishment.getCode());
}
```

Once it is `READY`, `onboarding.getCertificate().getHolder()` tells whose signature it is: show
`getCompanyName()` as the company (null for a natural person) and `getJobTitle()` as the holder's
job title. `getOrganization()` is the certificate's raw O, where some certification authorities
put their own name.

The .p12 can come from a `Path`, an `InputStream` or its bytes, up to 1 MiB; the SDK reads it once
and sends the same bytes on every retry.

To **renew an issuer's signature**, for test and live at once, run the same flow with the new
.p12: Flashpi recognizes the RUC (`getExistingIssuer()`) and `complete()` without a body adds the
certificate. `flashpi.issuers().certificates().upload(issuerId, upload)` instead uploads a
certificate only for the mode of the key you use (test or live).

To **ask the holder for the signature** (a worker, a customer) without the .p12 or its password
going through your servers, create a link for the issuer and share it:

```java
import ec.com.flashpi.models.CertificateUploadLink;

CertificateUploadLink link = flashpi.issuers().certificateUploadLinks().create(issuerId);
System.out.println(link.getUrl()); // share it: only this response has it
```

That person uploads the signature on a Flashpi page, with no user, and accepts an authorization you
can read later in `getAuthorization()`. The link works 7 days and for one signature of that
issuer's RUC, in the mode of your key, and creating another one revokes it. Flashpi does not keep
the address: `getUrl()` is null in `get()` and `list()`, and also when the response was lost and
the SDK retried. In that case, create another link. `certificateUploadLinks().get(issuerId,
linkId)` tells you its status, and `revoke(issuerId, linkId)` revokes it. When the signature is
accepted you receive `certificate.verified` or `certificate.pending`.

Flashpi tells you before a **signature expires**: the `certificate.expiring` event comes 30 and 7
days before, and `certificate.expired` when it expires. `getData().getValidUntil()` is the date.
There is no notice when the issuer already has another signature that lasts longer.

An accepted certificate lists in `getWarnings()` what to fix that does not stop it signing: a test
certificate that is not for the issuer's RUC is accepted with `ruc_mismatch` and signs test
documents only.

To **delete a certificate**, such as a signature you replaced or one you uploaded by mistake, use
`delete`: Flashpi erases the .p12 and its password at once, and the certificate never signs again
(until another certificate is accepted, issuing answers 409 `certificate_required` without creating
the document, and one created before that and not signed yet ends `FAILED` with that code, so upload
the new signature first). It returns the certificate with status `DELETED` and its `getDeletedAt()`:
its public data stays, so the documents it signed stay explainable, which is also why an issuer that
had a certificate cannot be deleted. Flashpi raises the `certificate.deleted` event.

```java
import ec.com.flashpi.models.Certificate;

Certificate deleted = flashpi.issuers().certificates().delete(issuerId, certificateId);
System.out.println(deleted.getStatus() + " " + deleted.getDeletedAt()); // DELETED and when
```

While documents are being signed with it, or while it is still `PROCESSING`, the API answers 409
`certificate_in_use`: try again in a few minutes. A certificate of the issuer onboarding serves test
and live (`getAllModes()`): once the issuer has live documents, deleting it needs an `fp_live_` key
(403 `live_key_required`). A 503 `service_unavailable` means the certificate is already deleted but
its .p12 still has to be erased: the SDK retries it, and calling `delete` again finishes it.
Deleting a deleted certificate changes nothing.

## Options

```java
import ec.com.flashpi.Flashpi;
import ec.com.flashpi.Language;
import java.time.Duration;

Flashpi flashpi =
    Flashpi.builder()
        .apiKey(System.getenv("FLASHPI_API_KEY")) // by default, the FLASHPI_API_KEY variable
        .language(Language.ES) // the messages' language: EN (default) or ES
        .timeout(Duration.ofSeconds(60)) // per attempt (with waitForAuthorization, at least the wait + 15 s)
        .maxRetries(2) // 0 turns the retries off
        .build();
```

Every method also takes, as its last argument, options of that request: `idempotencyKey`,
`timeout`, `maxRetries`, `language`, `correlationId` (your own id, which Flashpi logs) and extra
headers (ASCII only).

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
                .correlationId("order-42")
                .build());
```

To see the HTTP response and the request id, call the method through `withResponse()`:

```java
import ec.com.flashpi.ApiResponse;
import ec.com.flashpi.models.Document;

ApiResponse<Document> result = flashpi.documents().withResponse().get(documentId);
System.out.println(result.getData().getStatus() + " " + result.getStatusCode() + " " + result.getRequestId());
```

To send the requests with your own `java.net.http.HttpClient` (a proxy, another `SSLContext`,
your executor), pass it to `httpClient(...)`: it must not follow redirects, and you close it.

```java
import ec.com.flashpi.Flashpi;
import java.net.InetSocketAddress;
import java.net.ProxySelector;
import java.net.http.HttpClient;

Flashpi flashpi =
    Flashpi.builder()
        .httpClient(
            HttpClient.newBuilder()
                .proxy(ProxySelector.of(new InetSocketAddress("proxy.internal", 3128)))
                .followRedirects(HttpClient.Redirect.NEVER)
                .build())
        .build();
```

## Spring Boot 4

The SDK works with Spring Boot 2.7, 3 and 4. Spring Boot 4 uses Jackson 3, whose `ObjectMapper`
does not know the SDK's models (they are made for Jackson 2): do not take a model as a
`@RequestBody` or return one as it is from a controller. Convert it with a Jackson 2 `ObjectMapper`
(`new ObjectMapper().writeValueAsString(document)`), or turn on Spring Boot 4's Jackson 2 support
(`spring-boot-jackson2`).

## Servers only

Your API key is a secret: use the SDK on your servers, never in an Android app or in code that
runs on your users' devices. `flashpi.toString()` shows the environment and the URL, never the
key, and no exception carries it.

## License

[MIT](https://github.com/flashpi1/flashpi-java/blob/main/LICENSE) © 2026 SIGNIADIGITAL S.A.
