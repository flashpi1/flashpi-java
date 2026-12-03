package ec.com.flashpi.resources;

import ec.com.flashpi.ApiResponse;
import ec.com.flashpi.Page;
import ec.com.flashpi.RequestOptions;
import ec.com.flashpi.internal.Capture;
import ec.com.flashpi.internal.Engine;
import ec.com.flashpi.internal.Paths;
import ec.com.flashpi.internal.Readers;
import ec.com.flashpi.internal.RequestSpec;
import ec.com.flashpi.models.CreateExport;
import ec.com.flashpi.models.Export;
import ec.com.flashpi.models.ExportDownload;
import ec.com.flashpi.models.ExportsListParams;
import java.util.Objects;

/**
 * Bulk exports of an issuer's documents: a ZIP with the authorized XML and the RIDE (PDF) of each
 * authorized document of the API key's mode issued between two dates, and an index.csv of every
 * document of those dates.
 *
 * <p>Flashpi builds the ZIP in the background ({@code queued}, then {@code processing}): wait for
 * the {@code export.completed} or {@code export.failed} webhook, or follow it with {@code get()}.
 * Once it is {@code completed}, {@code downloadLink()} gives a link to the ZIP for 7 days. Exports
 * are free: they use no credits.
 */
public final class Exports extends Resource {
  private final WithResponse withResponse = new WithResponse(this);

  /**
   * Created by the client: use {@code flashpi.exports()}.
   *
   * @param engine the client's engine
   */
  public Exports(Engine engine) {
    super(engine);
  }

  /**
   * Queues an export of one issuer's documents issued between two dates (calendar dates in Ecuador,
   * both inclusive, at most one year, none after today). It starts {@code queued}. An issuer has at
   * most one export of each mode queued or being built: another one is 409 {@code
   * export_in_progress}. Needs a read_write API key.
   *
   * @param body the body
   * @return the export
   */
  public Export create(CreateExport body) {
    return create(body, null);
  }

  /**
   * Queues an export of one issuer's documents issued between two dates (calendar dates in Ecuador,
   * both inclusive, at most one year, none after today). It starts {@code queued}. An issuer has at
   * most one export of each mode queued or being built: another one is 409 {@code
   * export_in_progress}. Needs a read_write API key.
   *
   * @param body the body
   * @param options the call's options, or null
   * @return the export
   */
  public Export create(CreateExport body, RequestOptions options) {
    return request(
        RequestSpec.of("POST", "/v1/exports", Readers.json(Export.class))
            .body(Objects.requireNonNull(body, "body"))
            .options(options)
            .build());
  }

  /**
   * Lists the exports of the API key's mode, newest first.
   *
   * @return the first page; iterating it walks every page
   */
  public Page<Export> list() {
    return list(null, null);
  }

  /**
   * Lists the exports of the API key's mode, newest first.
   *
   * @param params the filters, or null
   * @return the first page; iterating it walks every page
   */
  public Page<Export> list(ExportsListParams params) {
    return list(params, null);
  }

  /**
   * Lists the exports of the API key's mode, newest first.
   *
   * @param params the filters, or null
   * @param options the call's options, or null
   * @return the first page; iterating it walks every page
   */
  public Page<Export> list(ExportsListParams params, RequestOptions options) {
    return list(
        RequestSpec.of("GET", "/v1/exports", Readers.list(Export.class))
            .query(params)
            .options(options)
            .build());
  }

  /**
   * Retrieves an export, to follow it while it is {@code queued} or {@code processing}.
   *
   * @param exportId the export's id
   * @return the export
   */
  public Export get(String exportId) {
    return get(exportId, null);
  }

  /**
   * Retrieves an export, to follow it while it is {@code queued} or {@code processing}.
   *
   * @param exportId the export's id
   * @param options the call's options, or null
   * @return the export
   */
  public Export get(String exportId, RequestOptions options) {
    return request(
        RequestSpec.of("GET", Paths.of("/v1/exports/{}", exportId), Readers.json(Export.class))
            .options(options)
            .build());
  }

  /**
   * A link to the ZIP of a {@code completed} export, straight from storage. It works for 5 minutes
   * (a download that started finishes): ask for a new one whenever you need it, until the export
   * expires. Fetch it with a plain HTTP request, without an Authorization header: the API key must
   * never go to the storage. 409 {@code export_not_ready} while it is queued, being built or after
   * it failed; 410 {@code export_expired} once its ZIP was deleted.
   *
   * @param exportId the export's id
   * @return the link, when it stops working and the ZIP's file name
   */
  public ExportDownload downloadLink(String exportId) {
    return downloadLink(exportId, null);
  }

  /**
   * A link to the ZIP of a {@code completed} export, straight from storage. It works for 5 minutes
   * (a download that started finishes): ask for a new one whenever you need it, until the export
   * expires. Fetch it with a plain HTTP request, without an Authorization header: the API key must
   * never go to the storage. 409 {@code export_not_ready} while it is queued, being built or after
   * it failed; 410 {@code export_expired} once its ZIP was deleted.
   *
   * @param exportId the export's id
   * @param options the call's options, or null
   * @return the link, when it stops working and the ZIP's file name
   */
  public ExportDownload downloadLink(String exportId, RequestOptions options) {
    return request(
        RequestSpec.of(
                "GET",
                Paths.of("/v1/exports/{}/download", exportId),
                Readers.json(ExportDownload.class))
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

  /** The methods of {@link Exports}, returning an {@link ApiResponse}. */
  public static final class WithResponse {
    private final Exports exports;

    WithResponse(Exports exports) {
      this.exports = exports;
    }

    /**
     * See {@link Exports#create(CreateExport)}.
     *
     * @param body the body
     * @return the export and the response
     */
    public ApiResponse<Export> create(CreateExport body) {
      return Capture.run(() -> exports.create(body));
    }

    /**
     * See {@link Exports#create(CreateExport, RequestOptions)}.
     *
     * @param body the body
     * @param options the call's options, or null
     * @return the export and the response
     */
    public ApiResponse<Export> create(CreateExport body, RequestOptions options) {
      return Capture.run(() -> exports.create(body, options));
    }

    /**
     * See {@link Exports#list()}.
     *
     * @return the first page and the response
     */
    public ApiResponse<Page<Export>> list() {
      return Capture.run(() -> exports.list());
    }

    /**
     * See {@link Exports#list(ExportsListParams)}.
     *
     * @param params the filters, or null
     * @return the first page and the response
     */
    public ApiResponse<Page<Export>> list(ExportsListParams params) {
      return Capture.run(() -> exports.list(params));
    }

    /**
     * See {@link Exports#list(ExportsListParams, RequestOptions)}.
     *
     * @param params the filters, or null
     * @param options the call's options, or null
     * @return the first page and the response
     */
    public ApiResponse<Page<Export>> list(ExportsListParams params, RequestOptions options) {
      return Capture.run(() -> exports.list(params, options));
    }

    /**
     * See {@link Exports#get(String)}.
     *
     * @param exportId the export's id
     * @return the export and the response
     */
    public ApiResponse<Export> get(String exportId) {
      return Capture.run(() -> exports.get(exportId));
    }

    /**
     * See {@link Exports#get(String, RequestOptions)}.
     *
     * @param exportId the export's id
     * @param options the call's options, or null
     * @return the export and the response
     */
    public ApiResponse<Export> get(String exportId, RequestOptions options) {
      return Capture.run(() -> exports.get(exportId, options));
    }

    /**
     * See {@link Exports#downloadLink(String)}.
     *
     * @param exportId the export's id
     * @return the link and the response
     */
    public ApiResponse<ExportDownload> downloadLink(String exportId) {
      return Capture.run(() -> exports.downloadLink(exportId));
    }

    /**
     * See {@link Exports#downloadLink(String, RequestOptions)}.
     *
     * @param exportId the export's id
     * @param options the call's options, or null
     * @return the link and the response
     */
    public ApiResponse<ExportDownload> downloadLink(String exportId, RequestOptions options) {
      return Capture.run(() -> exports.downloadLink(exportId, options));
    }
  }
}
