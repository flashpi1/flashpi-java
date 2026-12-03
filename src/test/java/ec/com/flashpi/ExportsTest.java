package ec.com.flashpi;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.fasterxml.jackson.databind.ObjectMapper;
import ec.com.flashpi.FakeHttpClient.Answer;
import ec.com.flashpi.Support.FakeTiming;
import ec.com.flashpi.exceptions.ApiException;
import ec.com.flashpi.exceptions.ConflictException;
import ec.com.flashpi.exceptions.UnprocessableEntityException;
import ec.com.flashpi.models.CreateExport;
import ec.com.flashpi.models.CreateWebhookEndpoint;
import ec.com.flashpi.models.EnabledEventType;
import ec.com.flashpi.models.Environment;
import ec.com.flashpi.models.ErrorCode;
import ec.com.flashpi.models.Event;
import ec.com.flashpi.models.EventType;
import ec.com.flashpi.models.EventsListParams;
import ec.com.flashpi.models.Export;
import ec.com.flashpi.models.ExportDownload;
import ec.com.flashpi.models.ExportEvent;
import ec.com.flashpi.models.ExportEventType;
import ec.com.flashpi.models.ExportStatus;
import ec.com.flashpi.models.ExportsListParams;
import ec.com.flashpi.models.FieldErrorCode;
import java.time.Duration;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

class ExportsTest {
  private static final ObjectMapper MAPPER = new ObjectMapper();
  private static final String ISSUER = "01a13eca-2e80-7c3d-9f21-5b8e4a6d0c17";
  private static final String EXPORT_ID = "019ad8c4-5b20-7e1f-a3c4-2d6e8f0a1b2c";

  private static final CreateExport BODY =
      CreateExport.builder()
          .issuerId(ISSUER)
          .issueDateFrom(LocalDate.of(2026, 11, 1))
          .issueDateTo(LocalDate.of(2026, 11, 30))
          .build();

  /** As the API answers a new export: the counts and dates that come later are null. */
  static final String QUEUED =
      "{\"id\":\""
          + EXPORT_ID
          + "\",\"issuerId\":\""
          + ISSUER
          + "\",\"environment\":\"test\",\"status\":\"queued\",\"issueDateFrom\":\"2026-11-01\","
          + "\"issueDateTo\":\"2026-11-30\",\"documentCount\":null,\"processedCount\":0,"
          + "\"xmlCount\":null,\"pdfCount\":null,\"sizeBytes\":null,\"failureCode\":null,"
          + "\"createdAt\":\"2026-12-02T15:04:05.123Z\",\"startedAt\":null,\"completedAt\":null,"
          + "\"expiresAt\":null}";

  static final String COMPLETED =
      "{\"id\":\""
          + EXPORT_ID
          + "\",\"issuerId\":\""
          + ISSUER
          + "\",\"environment\":\"live\",\"status\":\"completed\",\"issueDateFrom\":\"2026-11-01\","
          + "\"issueDateTo\":\"2026-11-30\",\"documentCount\":152,\"processedCount\":152,"
          + "\"xmlCount\":150,\"pdfCount\":149,\"sizeBytes\":4821337000,\"failureCode\":null,"
          + "\"createdAt\":\"2026-12-02T15:04:05.123Z\",\"startedAt\":\"2026-12-02T15:04:06Z\","
          + "\"completedAt\":\"2026-12-02T15:05:10Z\",\"expiresAt\":\"2026-12-09T15:05:10Z\"}";

  private static final String DOWNLOAD =
      "{\"url\":\"https://flashpi-exports.s3.us-east-1.amazonaws.com/live/x.zip?X-Amz-Signature=abc\","
          + "\"expiresAt\":\"2026-12-02T15:10:10Z\","
          + "\"filename\":\"flashpi-export-1790012345001-2026-11-01-2026-11-30.zip\"}";

  @Test
  void createPostsTheDatesWithAnIdempotencyKey() throws Exception {
    FakeHttpClient http = new FakeHttpClient().then(Answer.json(202, QUEUED));
    Export export = Support.client(http).exports().create(BODY);

    FakeHttpClient.Recorded request = http.last();
    assertEquals("POST", request.method);
    assertEquals("/v1/exports", request.path());
    assertNull(request.query());
    assertEquals(
        "{\"issuerId\":\""
            + ISSUER
            + "\",\"issueDateFrom\":\"2026-11-01\",\"issueDateTo\":\"2026-11-30\"}",
        request.bodyText());
    assertEquals("application/json", request.header("content-type"));
    assertEquals(36, request.header("idempotency-key").length());

    assertEquals(EXPORT_ID, export.getId());
    assertEquals(ExportStatus.QUEUED, export.getStatus());
    assertEquals(Environment.TEST, export.getEnvironment());
    assertEquals(0, export.getProcessedCount());
    // Null until the build starts or ends, and sent back as null.
    assertNull(export.getDocumentCount());
    assertTrue(export.has("documentCount"));
    assertNull(export.getXmlCount());
    assertNull(export.getPdfCount());
    assertNull(export.getSizeBytes());
    assertNull(export.getFailureCode());
    assertNull(export.getStartedAt());
    assertNull(export.getCompletedAt());
    assertNull(export.getExpiresAt());
    assertTrue(export.getAdditionalProperties().isEmpty());
    assertEquals(MAPPER.readTree(QUEUED), MAPPER.valueToTree(export));
  }

  @Test
  void createKeepsTheCallersKeyAndReusesItsKeyOnARetry() {
    FakeHttpClient http =
        new FakeHttpClient()
            .then(Answer.json(202, QUEUED))
            .then(Answer.status(503))
            .then(Answer.json(202, QUEUED));
    FakeTiming timing = new FakeTiming();
    Flashpi flashpi = Support.client(http, timing);
    flashpi.exports().create(BODY, RequestOptions.builder().idempotencyKey("export-nov").build());
    assertEquals("export-nov", http.last().header("idempotency-key"));

    flashpi.exports().create(BODY);
    String key = http.requests.get(1).header("idempotency-key");
    assertEquals(key, http.requests.get(2).header("idempotency-key"));
    assertEquals(http.requests.get(1).bodyText(), http.requests.get(2).bodyText());
    assertEquals(List.of(Duration.ofMillis(500)), timing.sleeps);
  }

  @Test
  void createNeedsABody() {
    Flashpi flashpi = Support.client(new FakeHttpClient());
    NullPointerException error =
        assertThrows(NullPointerException.class, () -> flashpi.exports().create(null));
    assertEquals("body", error.getMessage());
  }

  @Test
  void listSendsTheFiltersAndWalksEveryPage() {
    FakeHttpClient http =
        new FakeHttpClient()
            .then(Answer.json(200, Support.list(COMPLETED, true, "c1")))
            .then(Answer.json(200, Support.list(QUEUED, false, null)));
    ExportsListParams params =
        ExportsListParams.builder()
            .issuerId(ISSUER)
            .status(ExportStatus.COMPLETED)
            .limit(1)
            .build();
    List<Export> exports = new ArrayList<>();
    for (Export export : Support.client(http).exports().list(params)) {
      exports.add(export);
    }

    assertEquals(2, exports.size());
    assertEquals(ExportStatus.COMPLETED, exports.get(0).getStatus());
    assertEquals(ExportStatus.QUEUED, exports.get(1).getStatus());
    assertEquals("GET", http.requests.get(0).method);
    assertEquals("/v1/exports", http.requests.get(0).path());
    assertEquals("issuerId=" + ISSUER + "&status=completed&limit=1", http.requests.get(0).query());
    assertEquals(
        "issuerId=" + ISSUER + "&status=completed&limit=1&cursor=c1", http.requests.get(1).query());
    assertNull(http.requests.get(0).header("idempotency-key"));
  }

  @Test
  void listWithoutFiltersSendsNoQuery() {
    FakeHttpClient http =
        new FakeHttpClient().then(Answer.json(200, Support.list(QUEUED, false, null)));
    Page<Export> page = Support.client(http).exports().list();
    assertEquals(1, page.getData().size());
    assertNull(http.last().query());
  }

  @Test
  void getReadsACompletedExport() throws Exception {
    FakeHttpClient http = new FakeHttpClient().then(Answer.json(200, COMPLETED));
    Export export = Support.client(http).exports().get(EXPORT_ID);

    assertEquals("GET", http.last().method);
    assertEquals("/v1/exports/" + EXPORT_ID, http.last().path());
    assertEquals(EXPORT_ID, export.getId());
    assertEquals(ISSUER, export.getIssuerId());
    assertEquals(Environment.LIVE, export.getEnvironment());
    assertEquals(ExportStatus.COMPLETED, export.getStatus());
    assertEquals(LocalDate.of(2026, 11, 1), export.getIssueDateFrom());
    assertEquals(LocalDate.of(2026, 11, 30), export.getIssueDateTo());
    assertEquals(152, export.getDocumentCount());
    assertEquals(152, export.getProcessedCount());
    assertEquals(150, export.getXmlCount());
    assertEquals(149, export.getPdfCount());
    // An int64: a ZIP may be larger than an Integer.
    assertEquals(4_821_337_000L, export.getSizeBytes());
    assertNull(export.getFailureCode());
    assertEquals(OffsetDateTime.parse("2026-12-02T15:04:05.123Z"), export.getCreatedAt());
    assertEquals(OffsetDateTime.parse("2026-12-02T15:04:06Z"), export.getStartedAt());
    assertEquals(OffsetDateTime.parse("2026-12-02T15:05:10Z"), export.getCompletedAt());
    assertEquals(OffsetDateTime.parse("2026-12-09T15:05:10Z"), export.getExpiresAt());
    assertTrue(export.getAdditionalProperties().isEmpty());
    assertEquals(MAPPER.readTree(COMPLETED), MAPPER.valueToTree(export));
  }

  @Test
  void readsAFailedExportAndAStatusThisVersionDoesNotKnow() throws Exception {
    String failed =
        QUEUED
            .replace("\"queued\"", "\"failed\"")
            .replace("\"failureCode\":null", "\"failureCode\":\"build_failed\"");
    String archived = QUEUED.replace("\"queued\"", "\"archived\"");
    FakeHttpClient http =
        new FakeHttpClient().then(Answer.json(200, failed)).then(Answer.json(200, archived));
    Flashpi flashpi = Support.client(http);

    Export export = flashpi.exports().get(EXPORT_ID);
    assertEquals(ExportStatus.FAILED, export.getStatus());
    assertEquals("build_failed", export.getFailureCode());

    Export later = flashpi.exports().get(EXPORT_ID);
    assertEquals(ExportStatus.UNKNOWN, later.getStatus());
    assertEquals(MAPPER.readTree(archived), MAPPER.valueToTree(later));
    assertEquals(ExportStatus.EXPIRED, ExportStatus.fromValue("expired"));
    assertEquals(ExportStatus.PROCESSING, ExportStatus.fromValue("processing"));
  }

  @Test
  void downloadLinkOnlyReadsTheLink() {
    FakeHttpClient http = new FakeHttpClient().then(Answer.json(200, DOWNLOAD));
    ExportDownload link = Support.client(http).exports().downloadLink(EXPORT_ID);

    assertEquals(1, http.requests.size());
    assertEquals("GET", http.last().method);
    assertEquals("/v1/exports/" + EXPORT_ID + "/download", http.last().path());
    assertEquals("application/json", http.last().header("accept"));
    assertEquals(
        "https://flashpi-exports.s3.us-east-1.amazonaws.com/live/x.zip?X-Amz-Signature=abc",
        link.getUrl());
    assertEquals(OffsetDateTime.parse("2026-12-02T15:10:10Z"), link.getExpiresAt());
    assertEquals("flashpi-export-1790012345001-2026-11-01-2026-11-30.zip", link.getFilename());
    assertTrue(link.getAdditionalProperties().isEmpty());
  }

  @Test
  void theViewReturnsTheResponseOfEachCall() {
    FakeHttpClient http =
        new FakeHttpClient()
            .then(Answer.json(202, QUEUED).header("x-request-id", "req_create"))
            .then(Answer.json(200, DOWNLOAD).header("x-request-id", "req_link"));
    Flashpi flashpi = Support.client(http);
    ApiResponse<Export> created = flashpi.exports().withResponse().create(BODY);
    assertEquals(202, created.getStatusCode());
    assertEquals("req_create", created.getRequestId());
    assertEquals(ExportStatus.QUEUED, created.getData().getStatus());
    ApiResponse<ExportDownload> link = flashpi.exports().withResponse().downloadLink(EXPORT_ID);
    assertEquals("req_link", link.getRequestId());
  }

  @Test
  void anExportInProgressIsAConflictThatIsNotRetried() {
    FakeHttpClient http = new FakeHttpClient().always(Answer.problem(409, "export_in_progress"));
    ConflictException error =
        assertThrows(ConflictException.class, () -> Support.client(http).exports().create(BODY));
    assertEquals("export_in_progress", error.getCode());
    assertEquals(ErrorCode.EXPORT_IN_PROGRESS, error.getProblem().getCode());
    assertEquals(36, error.getIdempotencyKey().length());
    assertEquals(1, http.requests.size());
  }

  @Test
  void invalidDatesAreAValidationError() {
    FakeHttpClient http =
        new FakeHttpClient()
            .then(
                Answer.json(
                    422,
                    "{\"status\":422,\"code\":\"validation_failed\",\"errors\":["
                        + "{\"field\":\"issueDateTo\",\"code\":\"future_date\",\"message\":\"m\"},"
                        + "{\"field\":\"issueDateTo\",\"code\":\"date_too_late\",\"message\":\"m\"},"
                        + "{\"field\":\"issueDateTo\",\"code\":\"date_too_early\",\"message\":\"m\"}]}"));
    UnprocessableEntityException error =
        assertThrows(
            UnprocessableEntityException.class, () -> Support.client(http).exports().create(BODY));
    assertEquals(ErrorCode.VALIDATION_FAILED, error.getProblem().getCode());
    assertEquals(FieldErrorCode.FUTURE_DATE, error.getErrors().get(0).getCode());
    assertEquals(FieldErrorCode.DATE_TOO_LATE, error.getErrors().get(1).getCode());
    assertEquals(FieldErrorCode.DATE_TOO_EARLY, error.getErrors().get(2).getCode());
  }

  @Test
  void aLinkOfAnExportNotReadyOrExpiredIsThrownWithoutRetrying() {
    FakeHttpClient http =
        new FakeHttpClient()
            .then(Answer.problem(409, "export_not_ready"))
            .then(Answer.problem(410, "export_expired"));
    Flashpi flashpi = Support.client(http);

    ConflictException notReady =
        assertThrows(ConflictException.class, () -> flashpi.exports().downloadLink(EXPORT_ID));
    assertEquals("export_not_ready", notReady.getCode());
    assertEquals(ErrorCode.EXPORT_NOT_READY, notReady.getProblem().getCode());

    ApiException expired =
        assertThrows(ApiException.class, () -> flashpi.exports().downloadLink(EXPORT_ID));
    assertEquals(ApiException.class, expired.getClass());
    assertEquals(410, expired.getStatus());
    assertEquals("export_expired", expired.getCode());
    assertEquals(ErrorCode.EXPORT_EXPIRED, expired.getProblem().getCode());
    assertEquals(2, http.requests.size());
  }

  @Test
  void readsExportEvents() throws Exception {
    String completed =
        "{\"id\":\"01a14082-3c1d-7f0e-8b2a-6d5e4f3a2b10\",\"type\":\"export.completed\","
            + "\"environment\":\"live\",\"createdAt\":\"2026-12-02T15:05:10Z\",\"data\":"
            + COMPLETED
            + "}";
    String failed =
        "{\"id\":\"ev_2\",\"type\":\"export.failed\",\"environment\":\"test\","
            + "\"createdAt\":\"2026-12-02T15:05:10Z\",\"data\":"
            + QUEUED
                .replace("\"queued\"", "\"failed\"")
                .replace("\"failureCode\":null", "\"failureCode\":\"build_failed\"")
            + "}";
    String thin =
        "{\"id\":\"ev_3\",\"type\":\"export.completed\",\"environment\":\"live\","
            + "\"createdAt\":\"2026-12-02T15:05:10Z\"}";
    FakeHttpClient http =
        new FakeHttpClient()
            .then(Answer.json(200, completed))
            .then(Answer.json(200, Support.list(failed + "," + thin, false, null)));
    Flashpi flashpi = Support.client(http);

    ExportEvent event = assertInstanceOf(ExportEvent.class, flashpi.events().get("ev_1"));
    assertEquals(ExportEventType.EXPORT_COMPLETED, event.getType());
    assertEquals(Environment.LIVE, event.getEnvironment());
    assertEquals(ExportStatus.COMPLETED, event.getData().getStatus());
    assertEquals(150, event.getData().getXmlCount());
    assertEquals(MAPPER.readTree(completed), MAPPER.valueToTree(event));

    List<Event> events =
        flashpi
            .events()
            .list(EventsListParams.builder().type(EventType.EXPORT_FAILED).build())
            .getData();
    assertEquals("type=export.failed", http.last().query());
    ExportEvent failure = assertInstanceOf(ExportEvent.class, events.get(0));
    assertEquals(ExportEventType.EXPORT_FAILED, failure.getType());
    assertEquals("build_failed", failure.getData().getFailureCode());
    // A thin event has no data: read the export with get().
    ExportEvent withoutData = assertInstanceOf(ExportEvent.class, events.get(1));
    assertNull(withoutData.getData());
    assertInstanceOf(ExportEvent.class, MAPPER.readValue(thin, Event.class));
  }

  @Test
  void anEndpointCanReceiveExportAndCertificateDeletedEvents() {
    FakeHttpClient http = new FakeHttpClient().then(Answer.json(201, "{}"));
    Support.client(http)
        .webhookEndpoints()
        .create(
            CreateWebhookEndpoint.builder()
                .url("https://example.com/hook")
                .enabledEvents(
                    List.of(
                        EnabledEventType.EXPORT_COMPLETED,
                        EnabledEventType.EXPORT_FAILED,
                        EnabledEventType.CERTIFICATE_DELETED))
                .build());
    assertEquals(
        "{\"url\":\"https://example.com/hook\",\"enabledEvents\":"
            + "[\"export.completed\",\"export.failed\",\"certificate.deleted\"]}",
        http.last().bodyText());
    assertEquals(EventType.EXPORT_COMPLETED, EventType.fromValue("export.completed"));
    assertEquals(EventType.CERTIFICATE_DELETED, EventType.fromValue("certificate.deleted"));
  }
}
