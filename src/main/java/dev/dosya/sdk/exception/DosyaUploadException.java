package dev.dosya.sdk.exception;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * Thrown when a file upload operation fails.
 *
 * <p>Contains the upload session ID and, for multipart uploads, the part number
 * that failed. When {@link #isResumable()} is {@code true}, pass the session ID to
 * {@code client.upload().resume(...)}. When it is {@code false} (a single-request upload
 * of 50 MiB or less, or a session that already completed) the session cannot continue:
 * upload the file again with {@code client.upload().file(...)}. The session ID is still
 * useful for {@code client.upload().status(...)} and support requests.</p>
 *
 * @since 0.1.0
 */
public final class DosyaUploadException extends DosyaException {

    private final String sessionId;
    private final Integer partNumber;
    private final boolean resumable;

    /**
     * Creates a new upload exception with a session ID.
     *
     * @param message   the detail message
     * @param sessionId the upload session ID
     */
    public DosyaUploadException(@NotNull String message, @NotNull String sessionId) {
        this(message, sessionId, null, null);
    }

    /**
     * Creates a new upload exception with a session ID and part number.
     *
     * @param message    the detail message
     * @param sessionId  the upload session ID
     * @param partNumber the part number that failed, or {@code null}
     */
    public DosyaUploadException(@NotNull String message, @NotNull String sessionId, @Nullable Integer partNumber) {
        this(message, sessionId, partNumber, null);
    }

    /**
     * Creates a new upload exception with a session ID, part number, and cause.
     *
     * @param message    the detail message
     * @param sessionId  the upload session ID
     * @param partNumber the part number that failed, or {@code null}
     * @param cause      the underlying cause, or {@code null}
     */
    public DosyaUploadException(@NotNull String message, @NotNull String sessionId,
                                @Nullable Integer partNumber, @Nullable Throwable cause) {
        this(message, sessionId, partNumber, cause, true);
    }

    /**
     * Creates a new upload exception that says whether its session can be resumed.
     *
     * @param message    the detail message
     * @param sessionId  the upload session ID
     * @param partNumber the part number that failed, or {@code null}
     * @param cause      the underlying cause, or {@code null}
     * @param resumable  whether {@code upload().resume(sessionId, ...)} can continue the session
     * @since 0.3.1
     */
    public DosyaUploadException(@NotNull String message, @NotNull String sessionId,
                                @Nullable Integer partNumber, @Nullable Throwable cause, boolean resumable) {
        super(message, cause);
        this.sessionId = sessionId;
        this.partNumber = partNumber;
        this.resumable = resumable;
    }

    /**
     * Returns the upload session ID associated with this error.
     *
     * @return the session ID
     */
    public @NotNull String getSessionId() {
        return sessionId;
    }

    /**
     * Whether {@code client.upload().resume(getSessionId(), source)} can continue this upload.
     * {@code false} for single-request uploads (files of 50 MiB or less) and for sessions that
     * already completed: upload the file again instead.
     *
     * @return {@code true} when the session can be resumed
     * @since 0.3.1
     */
    public boolean isResumable() {
        return resumable;
    }

    /**
     * Returns the part number that failed, or {@code null} if not applicable.
     *
     * @return the failed part number, or {@code null}
     */
    public @Nullable Integer getPartNumber() {
        return partNumber;
    }
}
