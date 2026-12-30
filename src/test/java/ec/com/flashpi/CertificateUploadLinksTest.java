package ec.com.flashpi;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.fasterxml.jackson.databind.ObjectMapper;
import ec.com.flashpi.FakeHttpClient.Answer;
import ec.com.flashpi.exceptions.NotFoundException;
import ec.com.flashpi.models.CertificateUploadAuthorization;
import ec.com.flashpi.models.CertificateUploadLink;
import ec.com.flashpi.models.CertificateUploadLinkStatus;
import ec.com.flashpi.models.CertificateUploadLinksListParams;
import ec.com.flashpi.models.Environment;
import ec.com.flashpi.resources.CertificateUploadLinks;
import java.io.IOException;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

/** Links that let the holder of an issuer's signature upload it on a Flashpi page. */
class CertificateUploadLinksTest {
  private static final ObjectMapper MAPPER = new ObjectMapper();
  private static final String URL = "https://flashpi.com.ec/app/certificate-upload#token=t0k3n";
  private static final String AUTHORIZATION =
      "{\"acceptedAt\":\"2026-12-31T10:00:00Z\",\"version\":\"2026-12-30\","
          + "\"text\":\"Autorizo a Ofertas S.A. a guardar esta firma.\","
          + "\"ipAddress\":\"203.0.113.7\"}";

  private static String link(
      String status, String url, String certificateId, String authorization) {
    return "{\"id\":\"link\",\"issuerId\":\"issuer\",\"environment\":\"live\",\"status\":\""
        + status
        + "\",\"url\":"
        + (url == null ? "null" : "\"" + url + "\"")
        + ",\"attemptsLeft\":10,\"certificateId\":"
        + (certificateId == null ? "null" : "\"" + certificateId + "\"")
        + ",\"authorization\":"
        + authorization
        + ",\"expiresAt\":\"2027-01-06T15:00:00Z\",\"usedAt\":null,\"revokedAt\":"
        + (status.equals("revoked") ? "\"2026-12-30T16:00:00Z\"" : "null")
        + ",\"createdAt\":\"2026-12-30T15:00:00Z\"}";
  }

  private static CertificateUploadLinks links(FakeHttpClient http) {
    return Support.client(http).issuers().certificateUploadLinks();
  }

  @Test
  void createReturnsTheLinkWithItsUrl() throws Exception {
    String active = link("active", URL, null, "null");
    FakeHttpClient http = new FakeHttpClient().then(Answer.json(201, active));
    CertificateUploadLink created = links(http).create("issuer");

    FakeHttpClient.Recorded request = http.last();
    assertEquals("POST", request.method);
    assertEquals("/v1/issuers/issuer/certificate-upload-links", request.path());
    assertNotNull(request.header("idempotency-key"));
    assertNull(request.header("content-type"));
    assertEquals("", request.bodyText());

    assertEquals(URL, created.getUrl());
    assertEquals(CertificateUploadLinkStatus.ACTIVE, created.getStatus());
    assertEquals(Environment.LIVE, created.getEnvironment());
    assertEquals(10, created.getAttemptsLeft());
    assertNull(created.getCertificateId());
    assertNull(created.getAuthorization());
    assertEquals(OffsetDateTime.parse("2027-01-06T15:00:00Z"), created.getExpiresAt());
    assertTrue(created.getAdditionalProperties().isEmpty());
    assertEquals(MAPPER.readTree(active), MAPPER.valueToTree(created));
  }

  /** The API does not keep the url, so the answer it repeats for the same key has none. */
  @Test
  void aCreateRetriedAfterALostResponseHasNoUrl() {
    FakeHttpClient http =
        new FakeHttpClient()
            .then(Answer.failure(new IOException("reset")))
            .then(Answer.json(201, link("active", null, null, "null")));
    CertificateUploadLink retried = links(http).create("issuer");
    assertNull(retried.getUrl());
    assertTrue(retried.has("url"));
    assertEquals(CertificateUploadLinkStatus.ACTIVE, retried.getStatus());
    assertEquals(2, http.requests.size());
    String key = http.requests.get(0).header("idempotency-key");
    assertNotNull(key);
    assertEquals(key, http.requests.get(1).header("idempotency-key"));
  }

  @Test
  void listWalksEveryPage() {
    FakeHttpClient http =
        new FakeHttpClient()
            .then(
                Answer.json(
                    200, Support.list(link("active", null, null, "null"), true, "cursor-2")))
            .then(Answer.json(200, Support.list(link("expired", null, null, "null"), false, null)));
    List<CertificateUploadLinkStatus> statuses = new ArrayList<>();
    for (CertificateUploadLink link :
        links(http).list("issuer", CertificateUploadLinksListParams.builder().limit(1).build())) {
      assertNull(link.getUrl());
      statuses.add(link.getStatus());
    }
    assertEquals(
        List.of(CertificateUploadLinkStatus.ACTIVE, CertificateUploadLinkStatus.EXPIRED), statuses);
    assertEquals("GET", http.requests.get(0).method);
    assertEquals("/v1/issuers/issuer/certificate-upload-links", http.requests.get(0).path());
    assertEquals("limit=1", http.requests.get(0).query());
    assertEquals("limit=1&cursor=cursor-2", http.requests.get(1).query());
  }

  @Test
  void getReadsTheAuthorizationTheHolderAccepted() throws Exception {
    FakeHttpClient http =
        new FakeHttpClient().then(Answer.json(200, link("used", null, "cert", AUTHORIZATION)));
    CertificateUploadLink used = links(http).get("issuer", "link");
    assertEquals("GET", http.last().method);
    assertEquals("/v1/issuers/issuer/certificate-upload-links/link", http.last().path());
    assertEquals(CertificateUploadLinkStatus.USED, used.getStatus());
    assertEquals("cert", used.getCertificateId());
    CertificateUploadAuthorization authorization = used.getAuthorization();
    assertEquals(OffsetDateTime.parse("2026-12-31T10:00:00Z"), authorization.getAcceptedAt());
    assertEquals("2026-12-30", authorization.getVersion());
    assertEquals("Autorizo a Ofertas S.A. a guardar esta firma.", authorization.getText());
    assertEquals("203.0.113.7", authorization.getIpAddress());
    assertEquals(MAPPER.readTree(AUTHORIZATION), MAPPER.valueToTree(authorization));
  }

  @Test
  void revokeReturnsTheRevokedLink() {
    FakeHttpClient http =
        new FakeHttpClient()
            .then(
                Answer.json(200, link("revoked", null, null, "null"))
                    .header("x-request-id", "req_revoke"));
    ApiResponse<CertificateUploadLink> result = links(http).withResponse().revoke("issuer", "link");
    assertEquals(200, result.getStatusCode());
    assertEquals("req_revoke", result.getRequestId());
    assertEquals(CertificateUploadLinkStatus.REVOKED, result.getData().getStatus());
    assertEquals(OffsetDateTime.parse("2026-12-30T16:00:00Z"), result.getData().getRevokedAt());

    FakeHttpClient.Recorded request = http.last();
    assertEquals("DELETE", request.method);
    assertEquals("/v1/issuers/issuer/certificate-upload-links/link", request.path());
    assertNull(request.header("idempotency-key"));
    assertEquals("", request.bodyText());
  }

  @Test
  void aRetriedRevokeGetsTheRevokedLinkAgain() {
    FakeHttpClient http =
        new FakeHttpClient()
            .then(Answer.failure(new IOException("reset")))
            .then(Answer.json(200, link("revoked", null, null, "null")));
    assertEquals(
        CertificateUploadLinkStatus.REVOKED, links(http).revoke("issuer", "link").getStatus());
    assertEquals(2, http.requests.size());
  }

  /** Revoking keeps the link, so a retry answered 404 means it does not exist: never a null. */
  @Test
  void aRetriedRevokeThatFindsNothingIsNotFound() {
    FakeHttpClient http =
        new FakeHttpClient()
            .then(Answer.failure(new IOException("reset")))
            .then(Answer.problem(404, "not_found"));
    NotFoundException error =
        assertThrows(NotFoundException.class, () -> links(http).revoke("issuer", "link"));
    assertEquals("not_found", error.getCode());
    assertEquals(2, http.requests.size());
  }

  @Test
  void aStatusThisSdkDoesNotKnowIsUnknown() throws Exception {
    assertEquals(
        CertificateUploadLinkStatus.ATTEMPTS_EXHAUSTED,
        CertificateUploadLinkStatus.fromValue("attempts_exhausted"));
    CertificateUploadLink link =
        MAPPER.readValue("{\"status\":\"paused\"}", CertificateUploadLink.class);
    assertEquals(CertificateUploadLinkStatus.UNKNOWN, link.getStatus());
    assertFalse(link.has("url"));
  }
}
