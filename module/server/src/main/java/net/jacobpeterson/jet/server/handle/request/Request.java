package net.jacobpeterson.jet.server.handle.request;

import com.google.common.collect.ImmutableList;
import com.google.common.collect.ImmutableMap;
import com.google.common.io.ByteStreams;
import com.google.errorprone.annotations.concurrent.LazyInit;
import lombok.RequiredArgsConstructor;
import net.jacobpeterson.jet.common.http.header.Header;
import net.jacobpeterson.jet.common.http.header.accept.Accept;
import net.jacobpeterson.jet.common.http.header.acceptencoding.AcceptEncoding;
import net.jacobpeterson.jet.common.http.header.authorization.BasicAuthentication;
import net.jacobpeterson.jet.common.http.header.cachecontrol.request.RequestCacheControl;
import net.jacobpeterson.jet.common.http.header.contentdisposition.ContentDisposition;
import net.jacobpeterson.jet.common.http.header.contentencoding.ContentEncoding;
import net.jacobpeterson.jet.common.http.header.contenttype.ContentType;
import net.jacobpeterson.jet.common.http.header.cookie.Cookie;
import net.jacobpeterson.jet.common.http.header.etag.ETag;
import net.jacobpeterson.jet.common.http.header.headers.ImmutableHeaders;
import net.jacobpeterson.jet.common.http.header.ifrange.IfRange;
import net.jacobpeterson.jet.common.http.header.range.Range;
import net.jacobpeterson.jet.common.http.method.Method;
import net.jacobpeterson.jet.common.http.status.Status;
import net.jacobpeterson.jet.common.http.url.Url;
import net.jacobpeterson.jet.common.http.version.Version;
import net.jacobpeterson.jet.common.io.bounded.BoundException;
import net.jacobpeterson.jet.common.io.bounded.BoundedInputStream;
import net.jacobpeterson.jet.server.handle.Handle;
import net.jacobpeterson.jet.server.handle.exception.BodyStreamException;
import net.jacobpeterson.jet.server.handle.request.multipart.MultiPart;
import net.jacobpeterson.jet.server.handle.request.multipart.MultipartConfig;
import net.jacobpeterson.jet.server.handle.response.exception.StatusException;
import net.jacobpeterson.jet.server.route.Route;
import net.jacobpeterson.jet.server.route.RouteMatch;
import net.jacobpeterson.jet.server.route.simple.pathexact.PathExactRouteMatch;
import net.jacobpeterson.jet.server.route.simple.pathparameters.PathParametersRouteMatch;
import net.jacobpeterson.jet.server.route.simple.pathregex.PathRegexRouteMatch;
import net.jacobpeterson.jet.server.route.simple.pathstartswith.PathStartsWithRouteMatch;
import org.eclipse.jetty.http.HttpField;
import org.eclipse.jetty.http.MultiPartConfig;
import org.eclipse.jetty.http.MultiPartFormData.Parts;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.io.UncheckedIOException;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Optional;
import java.util.function.Predicate;
import java.util.stream.Stream;

import static com.google.common.collect.ImmutableList.toImmutableList;
import static com.google.common.collect.ImmutableListMultimap.toImmutableListMultimap;
import static com.google.common.io.ByteStreams.readFully;
import static java.nio.charset.StandardCharsets.UTF_8;
import static java.time.format.DateTimeFormatter.RFC_1123_DATE_TIME;
import static java.util.stream.StreamSupport.stream;
import static net.jacobpeterson.jet.common.http.header.Header.ACCEPT;
import static net.jacobpeterson.jet.common.http.header.Header.ACCEPT_ENCODING;
import static net.jacobpeterson.jet.common.http.header.Header.AUTHORIZATION;
import static net.jacobpeterson.jet.common.http.header.Header.CACHE_CONTROL;
import static net.jacobpeterson.jet.common.http.header.Header.CONTENT_ENCODING;
import static net.jacobpeterson.jet.common.http.header.Header.CONTENT_TYPE;
import static net.jacobpeterson.jet.common.http.header.Header.COOKIE;
import static net.jacobpeterson.jet.common.http.header.Header.IF_MATCH;
import static net.jacobpeterson.jet.common.http.header.Header.IF_MODIFIED_SINCE;
import static net.jacobpeterson.jet.common.http.header.Header.IF_NONE_MATCH;
import static net.jacobpeterson.jet.common.http.header.Header.IF_RANGE;
import static net.jacobpeterson.jet.common.http.header.Header.IF_UNMODIFIED_SINCE;
import static net.jacobpeterson.jet.common.http.header.Header.RANGE;
import static net.jacobpeterson.jet.common.http.status.Status.BAD_REQUEST_400;
import static net.jacobpeterson.jet.common.http.status.Status.CONTENT_TOO_LARGE_413;
import static net.jacobpeterson.jet.common.http.status.Status.RANGE_NOT_SATISFIABLE_416;
import static org.eclipse.jetty.http.MultiPartFormData.getParts;
import static org.eclipse.jetty.io.Content.Source.asInputStream;

/**
 * {@link Request} is a class that represents a web server request.
 * <p>
 * Note: this class is not thread-safe.
 */
@NullMarked
@RequiredArgsConstructor
@SuppressWarnings({"OptionalUsedAsFieldOrParameterType", "OptionalAssignedToNull"})
public final class Request {

    /**
     * The default body bound count: <code>8 MiB</code>
     */
    public static final int DEFAULT_BODY_BOUND_COUNT = 8 * 1024 * 1024;

    private final Handle handle;
    private @LazyInit @Nullable String localAddress;
    private @LazyInit @Nullable Integer localPort;
    private @LazyInit @Nullable String remoteAddress;
    private @LazyInit @Nullable Integer remotePort;
    private @LazyInit @Nullable Version version;
    private @LazyInit @Nullable Optional<Method> methodEnum;
    private @LazyInit @Nullable Url url;
    private @LazyInit @Nullable ImmutableHeaders headers;
    private @LazyInit @Nullable ImmutableMap<String, String> cookies;
    private @LazyInit @Nullable Optional<Accept> accept;
    private @LazyInit @Nullable Optional<AcceptEncoding> acceptEncoding;
    private @LazyInit @Nullable Optional<ContentType> contentType;
    private @LazyInit @Nullable Optional<ContentEncoding> contentEncoding;
    private @LazyInit @Nullable ImmutableList<Range> ranges;
    private @LazyInit @Nullable Optional<ETag> ifMatch;
    private @LazyInit @Nullable Optional<ETag> ifNoneMatch;
    private @LazyInit @Nullable Optional<ZonedDateTime> ifModifiedSince;
    private @LazyInit @Nullable Optional<ZonedDateTime> ifUnmodifiedSince;
    private @LazyInit @Nullable Optional<IfRange> ifRange;
    private @LazyInit @Nullable Optional<RequestCacheControl> cacheControl;
    private @LazyInit @Nullable Optional<BasicAuthentication> basicAuthentication;
    private @LazyInit @Nullable ImmutableList<MultiPart> bodyMultiParts;

    /**
     * @return the {@link Route} that provided the {@link RouteMatch}
     */
    public Route getRouteOfMatch() {
        return handle.getInternals().getRouteOfMatch();
    }

    /**
     * @return the {@link RouteMatch} from {@link Route#match(Handle)}
     */
    public RouteMatch getRouteMatch() {
        return handle.getInternals().getRouteMatch();
    }

    /**
     * @return {@link #getRouteMatch()} cast to {@link PathExactRouteMatch}
     */
    public PathExactRouteMatch getRoutePathExact() {
        return (PathExactRouteMatch) getRouteMatch();
    }

    /**
     * @return {@link #getRouteMatch()} cast to {@link PathStartsWithRouteMatch}
     */
    public PathStartsWithRouteMatch getRoutePathStartsWith() {
        return (PathStartsWithRouteMatch) getRouteMatch();
    }

    /**
     * @return {@link #getRouteMatch()} cast to {@link PathRegexRouteMatch}
     */
    public PathRegexRouteMatch getRoutePathRegex() {
        return (PathRegexRouteMatch) getRouteMatch();
    }

    /**
     * @return {@link #getRouteMatch()} cast to {@link PathParametersRouteMatch}
     */
    public PathParametersRouteMatch getRoutePathParameters() {
        return (PathParametersRouteMatch) getRouteMatch();
    }

    /**
     * @return internally-cached local address (usually an IP address of the server)
     */
    public String getLocalAddress() {
        if (localAddress == null) {
            localAddress = org.eclipse.jetty.server.Request.getLocalAddr(handle.getInternals().getRequest());
        }
        return localAddress;
    }

    /**
     * @return internally-cached local port (usually an IP port of the server)
     */
    public int getLocalPort() {
        if (localPort == null) {
            localPort = org.eclipse.jetty.server.Request.getLocalPort(handle.getInternals().getRequest());
        }
        return localPort;
    }

    /**
     * @return internally-cached remote address (usually an IP address of the client)
     */
    public String getRemoteAddress() {
        if (remoteAddress == null) {
            remoteAddress = org.eclipse.jetty.server.Request.getRemoteAddr(handle.getInternals().getRequest());
        }
        return remoteAddress;
    }

    /**
     * @return internally-cached remote port (usually an IP port of the client)
     */
    public int getRemotePort() {
        if (remotePort == null) {
            remotePort = org.eclipse.jetty.server.Request.getRemotePort(handle.getInternals().getRequest());
        }
        return remotePort;
    }

    /**
     * @return internally-cached {@link Version}
     */
    public Version getVersion() {
        if (version == null) {
            version = switch (handle.getInternals().getRequest().getConnectionMetaData().getHttpVersion()) {
                case HTTP_0_9 -> Version.HTTP_0_9;
                case HTTP_1_0 -> Version.HTTP_1_0;
                case HTTP_1_1 -> Version.HTTP_1_1;
                case HTTP_2 -> Version.HTTP_2;
                case HTTP_3 -> Version.HTTP_3;
            };
        }
        return version;
    }

    /**
     * @return the method {@link String}
     */
    public String getMethod() {
        return handle.getInternals().getRequest().getMethod();
    }

    /**
     * @return internally-cached {@link Method}, or <code>null</code> if {@link Method} has no mapping for
     * {@link #getMethod()}
     */
    public @Nullable Method getMethodEnum() {
        if (methodEnum == null) {
            methodEnum = Optional.ofNullable(Method.forString(getMethod()));
        }
        return methodEnum.orElse(null);
    }

    /**
     * @return internally-cached {@link Url#parse(String)}
     */
    public Url getUrl() throws StatusException {
        if (url == null) {
            final var requestUri = handle.getInternals().getRequest().getHttpURI().toString();
            try {
                url = Url.parse(requestUri);
            } catch (final Exception exception) {
                throw new StatusException(BAD_REQUEST_400, "Failed to parse request URL: " + requestUri, exception);
            }
        }
        return url;
    }

    /**
     * @return internally-cached {@link ImmutableHeaders}
     */
    public ImmutableHeaders getHeaders() {
        if (headers == null) {
            headers = ImmutableHeaders.create(handle.getInternals().getRequest().getHeaders().stream()
                    .collect(toImmutableListMultimap(HttpField::getName, HttpField::getValue)));
        }
        return headers;
    }

    /**
     * @return the {@link Header#CONTENT_LENGTH}, or <code>null</code> if unknown
     */
    public @Nullable Long getContentLength() {
        final var length = handle.getInternals().getRequest().getLength();
        return length == -1 ? null : length;
    }

    /**
     * @return internally-cached {@link #getHeaders()} {@link ImmutableHeaders#getCommaDelimited(String)}
     * {@link Header#ACCEPT} {@link Accept#parse(String)}
     */
    public @Nullable Accept getAccept() throws StatusException {
        if (accept == null) {
            final var accept = getHeaders().getCommaDelimited(ACCEPT.toString());
            try {
                this.accept = Optional.ofNullable(accept == null ? null : Accept.parse(accept));
            } catch (final Exception exception) {
                throw new StatusException(BAD_REQUEST_400, "Failed to parse `%s` header".formatted(ACCEPT),
                        exception);
            }
        }
        return accept.orElse(null);
    }

    /**
     * @return internally-cached {@link #getHeaders()} {@link ImmutableHeaders#getCommaDelimited(String)}
     * {@link Header#ACCEPT_ENCODING} {@link AcceptEncoding#parse(String)}
     */
    public @Nullable AcceptEncoding getAcceptEncoding() throws StatusException {
        if (acceptEncoding == null) {
            final var acceptEncoding = getHeaders().getCommaDelimited(ACCEPT_ENCODING.toString());
            try {
                this.acceptEncoding = Optional.ofNullable(acceptEncoding == null ? null :
                        AcceptEncoding.parse(acceptEncoding));
            } catch (final Exception exception) {
                throw new StatusException(BAD_REQUEST_400, "Failed to parse `%s` header".formatted(ACCEPT_ENCODING),
                        exception);
            }
        }
        return acceptEncoding.orElse(null);
    }

    /**
     * @return internally-cached {@link #getHeaders()} {@link ImmutableHeaders#getFirst(String)}
     * {@link Header#CONTENT_TYPE} {@link ContentType#parse(String)}
     */
    public @Nullable ContentType getContentType() throws StatusException {
        if (contentType == null) {
            final var contentType = getHeaders().getFirst(CONTENT_TYPE.toString());
            try {
                this.contentType = Optional.ofNullable(contentType == null ? null : ContentType.parse(contentType));
            } catch (final Exception exception) {
                throw new StatusException(BAD_REQUEST_400, "Failed to parse `%s` header".formatted(CONTENT_TYPE),
                        exception);
            }
        }
        return contentType.orElse(null);
    }

    /**
     * @return {@link #getContentType()} {@link ContentType#getCharset()}, defaulting to {@link StandardCharsets#UTF_8}
     */
    public Charset getCharset() {
        final var contentType = getContentType();
        if (contentType == null) {
            return UTF_8;
        }
        final var charset = contentType.getCharset();
        return charset != null ? charset : UTF_8;
    }

    /**
     * @return internally-cached {@link #getHeaders()} {@link ImmutableHeaders#getFirst(String)}
     * {@link Header#CONTENT_ENCODING} {@link ContentEncoding#parse(String)}
     */
    public @Nullable ContentEncoding getContentEncoding() throws StatusException {
        if (contentEncoding == null) {
            final var contentEncoding = getHeaders().getFirst(CONTENT_ENCODING.toString());
            try {
                this.contentEncoding = Optional.ofNullable(contentEncoding == null ? null :
                        ContentEncoding.parse(contentEncoding));
            } catch (final Exception exception) {
                throw new StatusException(BAD_REQUEST_400, "Failed to parse `%s` header".formatted(CONTENT_ENCODING),
                        exception);
            }
        }
        return contentEncoding.orElse(null);
    }

    /**
     * @return internally-cached {@link #getHeaders()} {@link ImmutableHeaders#getCommaDelimited(String)}
     * {@link Header#RANGE} {@link Range#parse(String)}
     */
    public ImmutableList<Range> getRanges() throws StatusException {
        if (ranges == null) {
            final var range = getHeaders().getCommaDelimited(RANGE.toString());
            if (range == null) {
                this.ranges = ImmutableList.of();
            } else {
                try {
                    this.ranges = Range.parse(range);
                } catch (final Exception exception) {
                    throw new StatusException(BAD_REQUEST_400, "Failed to parse `%s` header".formatted(RANGE),
                            exception);
                }
            }
        }
        return ranges;
    }

    /**
     * @return {@link #getRanges()} {@link ImmutableList#getFirst()}, or <code>null</code>
     *
     * @throws StatusException thrown with {@link Status#RANGE_NOT_SATISFIABLE_416} if {@link #getRanges()}
     *                         {@link ImmutableList#size()} is greater than one
     */
    public @Nullable Range getRange() throws StatusException {
        final var ranges = getRanges();
        if (ranges.size() > 1) {
            throw new StatusException(RANGE_NOT_SATISFIABLE_416, "Multiple ranges unsupported");
        }
        return ranges.isEmpty() ? null : ranges.getFirst();
    }

    /**
     * @return internally-cached {@link #getHeaders()} {@link ImmutableHeaders#getFirst(String)}
     * {@link Header#IF_MATCH} {@link ETag#parse(String)}
     */
    public @Nullable ETag getIfMatch() throws StatusException {
        if (ifMatch == null) {
            final var ifMatch = getHeaders().getFirst(IF_MATCH.toString());
            try {
                this.ifMatch = Optional.ofNullable(ifMatch == null ? null : ETag.parse(ifMatch));
            } catch (final Exception exception) {
                throw new StatusException(BAD_REQUEST_400, "Failed to parse `%s` header".formatted(IF_MATCH),
                        exception);
            }
        }
        return ifMatch.orElse(null);
    }

    /**
     * @return internally-cached {@link #getHeaders()} {@link ImmutableHeaders#getFirst(String)}
     * {@link Header#IF_NONE_MATCH} {@link ETag#parse(String)}
     */
    public @Nullable ETag getIfNoneMatch() throws StatusException {
        if (ifNoneMatch == null) {
            final var ifNoneMatch = getHeaders().getFirst(IF_NONE_MATCH.toString());
            try {
                this.ifNoneMatch = Optional.ofNullable(ifNoneMatch == null ? null : ETag.parse(ifNoneMatch));
            } catch (final Exception exception) {
                throw new StatusException(BAD_REQUEST_400, "Failed to parse `%s` header".formatted(IF_NONE_MATCH),
                        exception);
            }
        }
        return ifNoneMatch.orElse(null);
    }

    /**
     * @return internally-cached {@link #getHeaders()} {@link ImmutableHeaders#getFirst(String)}
     * {@link Header#IF_MODIFIED_SINCE} {@link ZonedDateTime#parse(CharSequence, DateTimeFormatter)}
     * {@link DateTimeFormatter#RFC_1123_DATE_TIME}
     */
    public @Nullable ZonedDateTime getIfModifiedSince() throws StatusException {
        if (ifModifiedSince == null) {
            final var ifModifiedSince = getHeaders().getFirst(IF_MODIFIED_SINCE.toString());
            try {
                this.ifModifiedSince = Optional.ofNullable(ifModifiedSince == null ? null :
                        ZonedDateTime.parse(ifModifiedSince, RFC_1123_DATE_TIME));
            } catch (final Exception exception) {
                throw new StatusException(BAD_REQUEST_400, "Failed to parse `%s` header".formatted(IF_MODIFIED_SINCE),
                        exception);
            }
        }
        return ifModifiedSince.orElse(null);
    }

    /**
     * @return internally-cached {@link #getHeaders()} {@link ImmutableHeaders#getFirst(String)}
     * {@link Header#IF_UNMODIFIED_SINCE} {@link ZonedDateTime#parse(CharSequence, DateTimeFormatter)}
     * {@link DateTimeFormatter#RFC_1123_DATE_TIME}
     */
    public @Nullable ZonedDateTime getIfUnmodifiedSince() throws StatusException {
        if (ifUnmodifiedSince == null) {
            final var ifUnmodifiedSince = getHeaders().getFirst(IF_UNMODIFIED_SINCE.toString());
            try {
                this.ifUnmodifiedSince = Optional.ofNullable(ifUnmodifiedSince == null ? null :
                        ZonedDateTime.parse(ifUnmodifiedSince, RFC_1123_DATE_TIME));
            } catch (final Exception exception) {
                throw new StatusException(BAD_REQUEST_400, "Failed to parse `%s` header".formatted(IF_UNMODIFIED_SINCE),
                        exception);
            }
        }
        return ifUnmodifiedSince.orElse(null);
    }

    /**
     * @return internally-cached {@link #getHeaders()} {@link ImmutableHeaders#getFirst(String)} {@link Header#IF_RANGE}
     * {@link IfRange#parse(String)}
     */
    public @Nullable IfRange getIfRange() throws StatusException {
        if (ifRange == null) {
            final var ifRange = getHeaders().getFirst(IF_RANGE.toString());
            try {
                this.ifRange = Optional.ofNullable(ifRange == null ? null : IfRange.parse(ifRange));
            } catch (final Exception exception) {
                throw new StatusException(BAD_REQUEST_400, "Failed to parse `%s` header".formatted(IF_RANGE),
                        exception);
            }
        }
        return ifRange.orElse(null);
    }

    /**
     * @return internally-cached {@link #getHeaders()} {@link ImmutableHeaders#getFirst(String)}
     * {@link Header#CACHE_CONTROL} {@link RequestCacheControl#parse(String)}
     */
    public @Nullable RequestCacheControl getCacheControl() throws StatusException {
        if (cacheControl == null) {
            final var cacheControl = getHeaders().getFirst(CACHE_CONTROL.toString());
            try {
                this.cacheControl = Optional.ofNullable(cacheControl == null ? null :
                        RequestCacheControl.parse(cacheControl));
            } catch (final Exception exception) {
                throw new StatusException(BAD_REQUEST_400, "Failed to parse `%s` header".formatted(CACHE_CONTROL),
                        exception);
            }
        }
        return cacheControl.orElse(null);
    }

    /**
     * @return internally-cached {@link #getHeaders()} {@link ImmutableHeaders#getSemicolonDelimited(String)}
     * {@link Header#COOKIE} {@link Cookie#parseRequestCookies(String)}
     */
    public ImmutableMap<String, String> getCookies() {
        if (cookies == null) {
            final var cookie = getHeaders().getSemicolonDelimited(COOKIE.toString());
            cookies = cookie == null ? ImmutableMap.of() : Cookie.parseRequestCookies(cookie);
        }
        return cookies;
    }

    /**
     * @return {@link #getCookies()} {@link ImmutableMap#get(Object)}
     */
    public @Nullable String getCookie(final String name) {
        return getCookies().get(name);
    }

    /**
     * @return internally-cached {@link #getHeaders()} {@link ImmutableHeaders#getFirst(String)}
     * {@link Header#AUTHORIZATION} {@link BasicAuthentication#parse(String)}
     */
    public @Nullable BasicAuthentication getBasicAuthentication() throws StatusException {
        if (basicAuthentication == null) {
            final var authorization = getHeaders().getFirst(AUTHORIZATION.toString());
            try {
                basicAuthentication = Optional.ofNullable(authorization == null ? null :
                        BasicAuthentication.parse(authorization));
            } catch (final Exception exception) {
                throw new StatusException(BAD_REQUEST_400, "Failed to parse `%s` header".formatted(AUTHORIZATION),
                        exception);
            }
        }
        return basicAuthentication.orElse(null);
    }

    /**
     * @return {@link #getBodyInputStream(Long)} with {@link #DEFAULT_BODY_BOUND_COUNT}
     */
    public BoundedInputStream getBodyInputStream() {
        return getBodyInputStream((long) DEFAULT_BODY_BOUND_COUNT);
    }

    /**
     * @return {@link #getBodyInputStream(Long, boolean)} with <code>throwOnClose</code> set to <code>true</code>
     */
    public BoundedInputStream getBodyInputStream(final @Nullable Long boundCount) {
        return getBodyInputStream(boundCount, true);
    }

    /**
     * Gets the body {@link InputStream} wrapped in a {@link BoundedInputStream}.
     *
     * @param boundCount   see {@link BoundedInputStream#BoundedInputStream(InputStream, Long, boolean)}
     * @param throwOnClose see {@link BoundedInputStream#BoundedInputStream(InputStream, Long, boolean)}
     *
     * @return the body {@link BoundedInputStream}
     *
     * @see BodyStreamException
     */
    public BoundedInputStream getBodyInputStream(final @Nullable Long boundCount, final boolean throwOnClose) {
        return new BoundedInputStream(new InputStream() {

            final InputStream inputStream = asInputStream(handle.getInternals().getRequest());

            @Override
            public int read() throws IOException {
                try {
                    return inputStream.read();
                } catch (final Exception exception) {
                    throw BodyStreamException.catching(exception);
                }
            }

            @Override
            public int read(final byte[] b) throws IOException {
                try {
                    return inputStream.read(b);
                } catch (final Exception exception) {
                    throw BodyStreamException.catching(exception);
                }
            }

            @Override
            public int read(final byte[] b, final int off, final int len) throws IOException {
                try {
                    return inputStream.read(b, off, len);
                } catch (final Exception exception) {
                    throw BodyStreamException.catching(exception);
                }
            }

            @Override
            public byte[] readAllBytes() throws IOException {
                try {
                    return inputStream.readAllBytes();
                } catch (final Exception exception) {
                    throw BodyStreamException.catching(exception);
                }
            }

            @Override
            public byte[] readNBytes(final int len) throws IOException {
                try {
                    return inputStream.readNBytes(len);
                } catch (final Exception exception) {
                    throw BodyStreamException.catching(exception);
                }
            }

            @Override
            public int readNBytes(final byte[] b, final int off, final int len) throws IOException {
                try {
                    return inputStream.readNBytes(b, off, len);
                } catch (final Exception exception) {
                    throw BodyStreamException.catching(exception);
                }
            }

            @Override
            public long skip(final long n) throws IOException {
                try {
                    return inputStream.skip(n);
                } catch (final Exception exception) {
                    throw BodyStreamException.catching(exception);
                }
            }

            @Override
            public void skipNBytes(final long n) throws IOException {
                try {
                    inputStream.skipNBytes(n);
                } catch (final Exception exception) {
                    throw BodyStreamException.catching(exception);
                }
            }

            @Override
            public int available() throws IOException {
                try {
                    return inputStream.available();
                } catch (final Exception exception) {
                    throw BodyStreamException.catching(exception);
                }
            }

            @Override
            public void close() throws IOException {
                try {
                    inputStream.close();
                } catch (final Exception exception) {
                    throw BodyStreamException.catching(exception);
                }
            }

            @Override
            public void mark(final int readlimit) {
                inputStream.mark(readlimit);
            }

            @Override
            public void reset() throws IOException {
                try {
                    inputStream.reset();
                } catch (final Exception exception) {
                    throw BodyStreamException.catching(exception);
                }
            }

            @Override
            public boolean markSupported() {
                return inputStream.markSupported();
            }

            @Override
            public long transferTo(final OutputStream out) throws IOException {
                try {
                    return inputStream.transferTo(out);
                } catch (final Exception exception) {
                    throw BodyStreamException.catching(exception);
                }
            }
        }, boundCount, throwOnClose);
    }

    /**
     * @return {@link #getBodyInputStream(Long, boolean)} with <code>boundCount</code> set to <code>null</code> and
     * <code>throwOnClose</code> set to <code>false</code>
     */
    public BoundedInputStream getBodyInputStreamUnbounded() {
        return getBodyInputStream(null, false);
    }

    /**
     * @return {@link #getBodyBytes(Integer)} with {@link #DEFAULT_BODY_BOUND_COUNT}
     */
    public byte[] getBodyBytes() {
        return getBodyBytes(DEFAULT_BODY_BOUND_COUNT);
    }

    /**
     * @param boundCount the bound count, or <code>null</code> for <code>{@link Integer#MAX_VALUE} - 8</code>
     *
     * @return {@link #getBodyInputStream(Long)} {@link ByteStreams#readFully(InputStream, byte[])} or
     * {@link InputStream#readAllBytes()} if {@link #getContentLength()} is <code>null</code>
     */
    public byte[] getBodyBytes(final @Nullable Integer boundCount) throws StatusException {
        final var appliedBoundCount = boundCount == null ? Integer.MAX_VALUE - 8 : boundCount.longValue();
        try (final var bodyInputStream = getBodyInputStream(appliedBoundCount)) {
            final var contentLength = getContentLength();
            if (contentLength != null) {
                if (contentLength > appliedBoundCount) {
                    throw new StatusException(CONTENT_TOO_LARGE_413);
                }
                final var bytes = new byte[contentLength.intValue()];
                readFully(bodyInputStream, bytes);
                return bytes;
            }
            return bodyInputStream.readAllBytes();
        } catch (final BoundException boundException) {
            throw new StatusException(CONTENT_TOO_LARGE_413, boundException);
        } catch (final IOException ioException) {
            throw new UncheckedIOException(ioException);
        }
    }

    /**
     * @return {@link #getBodyString(Integer)} with {@link #DEFAULT_BODY_BOUND_COUNT}
     */
    public String getBodyString() {
        return getBodyString(DEFAULT_BODY_BOUND_COUNT);
    }

    /**
     * @return {@link String#String(byte[], Charset)} with {@link #getBodyBytes(Integer)} and {@link #getCharset()}
     */
    public String getBodyString(final @Nullable Integer boundCount) throws StatusException {
        final var bodyBytes = getBodyBytes(boundCount);
        final var charset = getCharset();
        try {
            return new String(bodyBytes, charset);
        } catch (final Exception exception) {
            throw new StatusException(BAD_REQUEST_400, exception);
        }
    }

    /**
     * @return {@link #getBodyMultiParts(MultipartConfig)} with <code>config</code> set to <code>null</code>
     */
    public ImmutableList<MultiPart> getBodyMultiParts() {
        return getBodyMultiParts(null);
    }

    /**
     * @param config the {@link MultipartConfig}, or <code>null</code> for {@link MultipartConfig#DEFAULT}
     *
     * @return the internally-cached {@link MultiPart} {@link ImmutableList} read from the body
     *
     * @see BodyStreamException
     */
    public ImmutableList<MultiPart> getBodyMultiParts(final @Nullable MultipartConfig config) throws StatusException {
        if (bodyMultiParts == null) {
            final var request = handle.getInternals().getRequest();
            final var contentType = getHeaders().getFirst(CONTENT_TYPE.toString());
            final var jetConfig = config != null ? config : MultipartConfig.DEFAULT;
            final var jettyConfig = new MultiPartConfig.Builder()
                    .maxSize(jetConfig.getMaxTotalSize())
                    .maxParts(jetConfig.getMaxPartCount())
                    .maxPartSize(jetConfig.getMaxPartSize())
                    .maxMemoryPartSize(jetConfig.getPartSizeMemoryToDiskThreshold())
                    .location(jetConfig.getTemporaryDirectory())
                    .build();
            final Parts parts;
            try {
                parts = getParts(request, request, contentType, jettyConfig);
            } catch (final Exception exception) {
                if (BodyStreamException.matches(exception)) {
                    throw new UncheckedIOException(new BodyStreamException(exception));
                }
                throw new StatusException(BAD_REQUEST_400, exception);
            }
            bodyMultiParts = stream(parts.spliterator(), false)
                    .map(MultiPart::new)
                    .collect(toImmutableList());
        }
        return bodyMultiParts;
    }

    /**
     * @return {@link #getBodyMultiPart(MultipartConfig, String)} with <code>config</code> set to <code>null</code>
     */
    public @Nullable MultiPart getBodyMultiPart(final String name) {
        return getBodyMultiPart(null, name);
    }

    /**
     * @return {@link #getBodyMultiParts(MultipartConfig)} {@link Stream#filter(Predicate)} for
     * {@link MultiPart#getContentDisposition()} {@link ContentDisposition#getName()} equal to the given
     * <code>name</code>, or <code>null</code>
     */
    public @Nullable MultiPart getBodyMultiPart(final @Nullable MultipartConfig config, final String name) {
        return getBodyMultiParts(config).stream()
                .filter(multiPart -> multiPart.getContentDisposition() != null &&
                        name.equals(multiPart.getContentDisposition().getName()))
                .findFirst()
                .orElse(null);
    }
}
