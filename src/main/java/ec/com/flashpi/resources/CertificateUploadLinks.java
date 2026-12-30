package ec.com.flashpi.resources;

import ec.com.flashpi.ApiResponse;
import ec.com.flashpi.Page;
import ec.com.flashpi.RequestOptions;
import ec.com.flashpi.internal.Capture;
import ec.com.flashpi.internal.Engine;
import ec.com.flashpi.internal.Paths;
import ec.com.flashpi.internal.Readers;
import ec.com.flashpi.internal.RequestSpec;
import ec.com.flashpi.models.CertificateUploadLink;
import ec.com.flashpi.models.CertificateUploadLinksListParams;

/**
 * Links you share with the holder of an issuer's signature, who uploads the .p12 and its password
 * on a Flashpi page, with no user: neither goes through your servers.
 */
public final class CertificateUploadLinks extends Resource {
  private final WithResponse withResponse = new WithResponse(this);

  /**
   * Created by the client: use {@code flashpi.issuers().certificateUploadLinks()}.
   *
   * @param engine the client's engine
   */
  public CertificateUploadLinks(Engine engine) {
    super(engine);
  }

  /**
   * Creates a link for the issuer, for the mode of the API key (test or live), and revokes the one
   * that was open for the same issuer and mode. It works 7 days and until a certificate uploaded
   * with it is accepted, which must be for the issuer's RUC; the holder has 10 uploads.
   *
   * <p>Share its {@code getUrl()} yourself: Flashpi writes to nobody. Only this response has it,
   * and Flashpi does not keep it. So it is null when the SDK retried because the first response was
   * lost (the retry sends the same {@code Idempotency-Key}), and in {@code get()} and {@code
   * list()}: create another link then.
   *
   * @param issuerId the issuer's id
   * @return the link
   */
  public CertificateUploadLink create(String issuerId) {
    return create(issuerId, null);
  }

  /**
   * Creates a link for the issuer, for the mode of the API key (test or live), and revokes the one
   * that was open for the same issuer and mode. It works 7 days and until a certificate uploaded
   * with it is accepted, which must be for the issuer's RUC; the holder has 10 uploads.
   *
   * <p>Share its {@code getUrl()} yourself: Flashpi writes to nobody. Only this response has it,
   * and Flashpi does not keep it. So it is null when the SDK retried because the first response was
   * lost (the retry sends the same {@code Idempotency-Key}), and in {@code get()} and {@code
   * list()}: create another link then.
   *
   * @param issuerId the issuer's id
   * @param options the call's options, or null
   * @return the link
   */
  public CertificateUploadLink create(String issuerId, RequestOptions options) {
    return request(
        RequestSpec.of(
                "POST",
                Paths.of("/v1/issuers/{}/certificate-upload-links", issuerId),
                Readers.json(CertificateUploadLink.class))
            .options(options)
            .build());
  }

  /**
   * Lists the links of an issuer, newest first.
   *
   * @param issuerId the issuer's id
   * @return the first page; iterating it walks every page
   */
  public Page<CertificateUploadLink> list(String issuerId) {
    return list(issuerId, null, null);
  }

  /**
   * Lists the links of an issuer, newest first.
   *
   * @param issuerId the issuer's id
   * @param params the filters, or null
   * @return the first page; iterating it walks every page
   */
  public Page<CertificateUploadLink> list(
      String issuerId, CertificateUploadLinksListParams params) {
    return list(issuerId, params, null);
  }

  /**
   * Lists the links of an issuer, newest first.
   *
   * @param issuerId the issuer's id
   * @param params the filters, or null
   * @param options the call's options, or null
   * @return the first page; iterating it walks every page
   */
  public Page<CertificateUploadLink> list(
      String issuerId, CertificateUploadLinksListParams params, RequestOptions options) {
    return list(
        RequestSpec.of(
                "GET",
                Paths.of("/v1/issuers/{}/certificate-upload-links", issuerId),
                Readers.list(CertificateUploadLink.class))
            .query(params)
            .options(options)
            .build());
  }

  /**
   * Retrieves a link: its {@code getStatus()}, the certificate of its last upload ({@code
   * getCertificateId()}) and the authorization the holder accepted ({@code getAuthorization()}). To
   * follow it without asking, listen to {@code certificate.verified} and {@code
   * certificate.pending}.
   *
   * @param issuerId the issuer's id
   * @param linkId the link's id
   * @return the link
   */
  public CertificateUploadLink get(String issuerId, String linkId) {
    return get(issuerId, linkId, null);
  }

  /**
   * Retrieves a link: its {@code getStatus()}, the certificate of its last upload ({@code
   * getCertificateId()}) and the authorization the holder accepted ({@code getAuthorization()}). To
   * follow it without asking, listen to {@code certificate.verified} and {@code
   * certificate.pending}.
   *
   * @param issuerId the issuer's id
   * @param linkId the link's id
   * @param options the call's options, or null
   * @return the link
   */
  public CertificateUploadLink get(String issuerId, String linkId, RequestOptions options) {
    return request(
        RequestSpec.of(
                "GET",
                Paths.of("/v1/issuers/{}/certificate-upload-links/{}", issuerId, linkId),
                Readers.json(CertificateUploadLink.class))
            .options(options)
            .build());
  }

  /**
   * Revokes a link at once and returns it. A certificate that is already being verified goes on.
   *
   * @param issuerId the issuer's id
   * @param linkId the link's id
   * @return the link
   */
  public CertificateUploadLink revoke(String issuerId, String linkId) {
    return revoke(issuerId, linkId, null);
  }

  /**
   * Revokes a link at once and returns it. A certificate that is already being verified goes on.
   *
   * @param issuerId the issuer's id
   * @param linkId the link's id
   * @param options the call's options, or null
   * @return the link
   */
  public CertificateUploadLink revoke(String issuerId, String linkId, RequestOptions options) {
    return request(
        RequestSpec.of(
                "DELETE",
                Paths.of("/v1/issuers/{}/certificate-upload-links/{}", issuerId, linkId),
                Readers.json(CertificateUploadLink.class))
            .keepsDeleted()
            .options(options)
            .build());
  }

  /**
   * The same methods, returning the HTTP response and request id with the data.
   *
   * @return the view
   */
  public WithResponse withResponse() {
    return withResponse;
  }

  /** The methods of {@link CertificateUploadLinks}, returning an {@link ApiResponse}. */
  public static final class WithResponse {
    private final CertificateUploadLinks links;

    WithResponse(CertificateUploadLinks links) {
      this.links = links;
    }

    /**
     * See {@link CertificateUploadLinks#create(String)}.
     *
     * @param issuerId the issuer's id
     * @return the link and the response
     */
    public ApiResponse<CertificateUploadLink> create(String issuerId) {
      return Capture.run(() -> links.create(issuerId));
    }

    /**
     * See {@link CertificateUploadLinks#create(String, RequestOptions)}.
     *
     * @param issuerId the issuer's id
     * @param options the call's options, or null
     * @return the link and the response
     */
    public ApiResponse<CertificateUploadLink> create(String issuerId, RequestOptions options) {
      return Capture.run(() -> links.create(issuerId, options));
    }

    /**
     * See {@link CertificateUploadLinks#list(String)}.
     *
     * @param issuerId the issuer's id
     * @return the first page and the response
     */
    public ApiResponse<Page<CertificateUploadLink>> list(String issuerId) {
      return Capture.run(() -> links.list(issuerId));
    }

    /**
     * See {@link CertificateUploadLinks#list(String, CertificateUploadLinksListParams)}.
     *
     * @param issuerId the issuer's id
     * @param params the filters, or null
     * @return the first page and the response
     */
    public ApiResponse<Page<CertificateUploadLink>> list(
        String issuerId, CertificateUploadLinksListParams params) {
      return Capture.run(() -> links.list(issuerId, params));
    }

    /**
     * See {@link CertificateUploadLinks#list(String, CertificateUploadLinksListParams,
     * RequestOptions)}.
     *
     * @param issuerId the issuer's id
     * @param params the filters, or null
     * @param options the call's options, or null
     * @return the first page and the response
     */
    public ApiResponse<Page<CertificateUploadLink>> list(
        String issuerId, CertificateUploadLinksListParams params, RequestOptions options) {
      return Capture.run(() -> links.list(issuerId, params, options));
    }

    /**
     * See {@link CertificateUploadLinks#get(String, String)}.
     *
     * @param issuerId the issuer's id
     * @param linkId the link's id
     * @return the link and the response
     */
    public ApiResponse<CertificateUploadLink> get(String issuerId, String linkId) {
      return Capture.run(() -> links.get(issuerId, linkId));
    }

    /**
     * See {@link CertificateUploadLinks#get(String, String, RequestOptions)}.
     *
     * @param issuerId the issuer's id
     * @param linkId the link's id
     * @param options the call's options, or null
     * @return the link and the response
     */
    public ApiResponse<CertificateUploadLink> get(
        String issuerId, String linkId, RequestOptions options) {
      return Capture.run(() -> links.get(issuerId, linkId, options));
    }

    /**
     * See {@link CertificateUploadLinks#revoke(String, String)}.
     *
     * @param issuerId the issuer's id
     * @param linkId the link's id
     * @return the link and the response
     */
    public ApiResponse<CertificateUploadLink> revoke(String issuerId, String linkId) {
      return Capture.run(() -> links.revoke(issuerId, linkId));
    }

    /**
     * See {@link CertificateUploadLinks#revoke(String, String, RequestOptions)}.
     *
     * @param issuerId the issuer's id
     * @param linkId the link's id
     * @param options the call's options, or null
     * @return the link and the response
     */
    public ApiResponse<CertificateUploadLink> revoke(
        String issuerId, String linkId, RequestOptions options) {
      return Capture.run(() -> links.revoke(issuerId, linkId, options));
    }
  }
}
