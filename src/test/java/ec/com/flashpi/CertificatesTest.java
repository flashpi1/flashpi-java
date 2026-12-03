package ec.com.flashpi;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.fasterxml.jackson.databind.ObjectMapper;
import ec.com.flashpi.FakeHttpClient.Answer;
import ec.com.flashpi.Support.FakeTiming;
import ec.com.flashpi.exceptions.ConflictException;
import ec.com.flashpi.exceptions.InternalServerException;
import ec.com.flashpi.exceptions.NotFoundException;
import ec.com.flashpi.exceptions.PermissionDeniedException;
import ec.com.flashpi.models.Certificate;
import ec.com.flashpi.models.CertificateEvent;
import ec.com.flashpi.models.CertificateEventType;
import ec.com.flashpi.models.CertificateStatus;
import ec.com.flashpi.models.ErrorCode;
import ec.com.flashpi.models.Event;
import java.io.IOException;
import java.time.Duration;
import java.time.OffsetDateTime;
import java.util.List;
import org.junit.jupiter.api.Test;

/** Deleting a certificate, which the API keeps with status deleted. */
class CertificatesTest {
  private static final ObjectMapper MAPPER = new ObjectMapper();

  static final String DELETED =
      "{\"id\":\"cert\",\"issuerId\":\"issuer\",\"environment\":\"test\",\"allModes\":false,"
          + "\"status\":\"deleted\",\"usable\":false,\"ruc\":\"1790000000001\",\"warnings\":[],"
          + "\"deletedAt\":\"2026-12-02T16:00:00Z\",\"createdAt\":\"2026-11-02T16:00:00Z\","
          + "\"updatedAt\":\"2026-12-02T16:00:00Z\"}";

  @Test
  void deleteReturnsTheDeletedCertificate() throws Exception {
    FakeHttpClient http = new FakeHttpClient().then(Answer.json(200, DELETED));
    Certificate certificate =
        Support.client(http).issuers().certificates().delete("issuer", "cert");

    FakeHttpClient.Recorded request = http.last();
    assertEquals("DELETE", request.method);
    assertEquals("/v1/issuers/issuer/certificates/cert", request.path());
    assertNull(request.header("idempotency-key"));
    assertNull(request.header("content-type"));
    assertEquals("", request.bodyText());

    assertEquals(CertificateStatus.DELETED, certificate.getStatus());
    assertEquals(OffsetDateTime.parse("2026-12-02T16:00:00Z"), certificate.getDeletedAt());
    assertFalse(certificate.getUsable());
    assertTrue(certificate.getAdditionalProperties().isEmpty());
    assertEquals(MAPPER.readTree(DELETED), MAPPER.valueToTree(certificate));
  }

  @Test
  void aCertificateThatIsNotDeletedHasNoDeletedAt() throws Exception {
    Certificate certificate =
        MAPPER.readValue("{\"status\":\"accepted\",\"deletedAt\":null}", Certificate.class);
    assertEquals(CertificateStatus.ACCEPTED, certificate.getStatus());
    assertNull(certificate.getDeletedAt());
    assertTrue(certificate.has("deletedAt"));
    assertEquals(CertificateStatus.DELETED, CertificateStatus.fromValue("deleted"));
  }

  @Test
  void theViewReturnsTheCertificateWithItsResponse() {
    FakeHttpClient http =
        new FakeHttpClient().then(Answer.json(200, DELETED).header("x-request-id", "req_delete"));
    ApiResponse<Certificate> result =
        Support.client(http).issuers().certificates().withResponse().delete("issuer", "cert");
    assertEquals(200, result.getStatusCode());
    assertEquals("req_delete", result.getRequestId());
    assertEquals(CertificateStatus.DELETED, result.getData().getStatus());
  }

  @Test
  void aCertificateInUseIsAConflictThatIsNotRetried() {
    FakeHttpClient http = new FakeHttpClient().always(Answer.problem(409, "certificate_in_use"));
    ConflictException error =
        assertThrows(
            ConflictException.class,
            () -> Support.client(http).issuers().certificates().delete("issuer", "cert"));
    assertEquals("certificate_in_use", error.getCode());
    assertEquals(ErrorCode.CERTIFICATE_IN_USE, error.getProblem().getCode());
    assertNull(error.getIdempotencyKey());
    assertEquals(1, http.requests.size());
  }

  @Test
  void aTestKeyCannotDeleteACertificateThatSignsLiveDocuments() {
    FakeHttpClient http = new FakeHttpClient().always(Answer.problem(403, "live_key_required"));
    PermissionDeniedException error =
        assertThrows(
            PermissionDeniedException.class,
            () -> Support.client(http).issuers().certificates().delete("issuer", "cert"));
    assertEquals(ErrorCode.LIVE_KEY_REQUIRED, error.getProblem().getCode());
    assertEquals(1, http.requests.size());
  }

  /** Deleted, but its .p12 is not erased yet: deleting it again finishes it. */
  @Test
  void aDeleteWhoseEraseMustBeRetriedIsRetried() {
    FakeHttpClient http =
        new FakeHttpClient()
            .then(Answer.problem(503, "service_unavailable"))
            .then(Answer.json(200, DELETED));
    FakeTiming timing = new FakeTiming();
    Certificate certificate =
        Support.client(http, timing).issuers().certificates().delete("issuer", "cert");
    assertEquals(CertificateStatus.DELETED, certificate.getStatus());
    assertEquals(2, http.requests.size());
    assertEquals("DELETE", http.requests.get(1).method);
    assertEquals("/v1/issuers/issuer/certificates/cert", http.requests.get(1).path());
    assertEquals(List.of(Duration.ofMillis(500)), timing.sleeps);
  }

  @Test
  void anEraseThatKeepsFailingIsThrownAfterTheRetries() {
    FakeHttpClient http = new FakeHttpClient().always(Answer.problem(503, "service_unavailable"));
    InternalServerException error =
        assertThrows(
            InternalServerException.class,
            () -> Support.client(http).issuers().certificates().delete("issuer", "cert"));
    assertEquals(ErrorCode.SERVICE_UNAVAILABLE, error.getProblem().getCode());
    assertEquals(3, http.requests.size());
  }

  @Test
  void aRetriedDeleteGetsTheDeletedCertificateAgain() {
    FakeHttpClient http =
        new FakeHttpClient()
            .then(Answer.failure(new IOException("reset")))
            .then(Answer.json(200, DELETED));
    Certificate certificate =
        Support.client(http).issuers().certificates().delete("issuer", "cert");
    assertEquals(CertificateStatus.DELETED, certificate.getStatus());
    assertEquals(2, http.requests.size());
  }

  /**
   * The API keeps deleted certificates, so a retry answered 404 means the certificate never
   * existed, unlike a webhook endpoint whose retried delete finds it gone.
   */
  @Test
  void aRetriedDeleteThatFindsNothingIsNotFound() {
    FakeHttpClient http =
        new FakeHttpClient()
            .then(Answer.failure(new IOException("reset")))
            .then(Answer.problem(404, "not_found"));
    NotFoundException error =
        assertThrows(
            NotFoundException.class,
            () -> Support.client(http).issuers().certificates().delete("issuer", "cert"));
    assertEquals("not_found", error.getCode());
    assertEquals(2, http.requests.size());
  }

  @Test
  void readsTheCertificateDeletedEvent() throws Exception {
    String body =
        "{\"id\":\"ev_1\",\"type\":\"certificate.deleted\",\"environment\":\"test\","
            + "\"createdAt\":\"2026-12-02T16:00:00Z\",\"data\":"
            + DELETED
            + "}";
    FakeHttpClient http = new FakeHttpClient().then(Answer.json(200, body));
    CertificateEvent event =
        assertInstanceOf(CertificateEvent.class, Support.client(http).events().get("ev_1"));
    assertEquals(CertificateEventType.CERTIFICATE_DELETED, event.getType());
    assertEquals(CertificateStatus.DELETED, event.getData().getStatus());
    assertEquals(OffsetDateTime.parse("2026-12-02T16:00:00Z"), event.getData().getDeletedAt());
    assertEquals(MAPPER.readTree(body), MAPPER.valueToTree(event));
    assertInstanceOf(
        CertificateEvent.class,
        MAPPER.readValue("{\"id\":\"ev_2\",\"type\":\"certificate.deleted\"}", Event.class));
  }
}
