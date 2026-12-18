# Changelog

All notable changes to this project will be documented in this file.

The format is based on [Keep a Changelog](https://keepachangelog.com/en/1.1.0/),
and this project adheres to [Semantic Versioning](https://semver.org/spec/v2.0.0.html).

## [Unreleased]

### Added

- `DosyaUploadException.isResumable()`. It is `false` when the session cannot be continued with `upload().resume()`: a failed single-request upload (files of 50 MiB or less, whose session the server closes as soon as the request fails) or a session that already completed. Upload the file again in that case. Multipart failures stay resumable. Existing constructors default to resumable, and a new constructor takes the flag.

### Fixed

- A failed upload of a file of 50 MiB or less no longer looks resumable. Its exception carried a session id that `resume()` then refused with "Cannot resume a single-request upload session". That refusal now says to upload the file again.
- README: API keys are created under **Profile > API keys**, not Settings, and the scope table lists the `backup` permission.

## [0.3.0] - 2026-12-11

Brings the SDK in line with the current dosya.dev API. Several 0.2.1 methods did not work against the API at all; they are fixed here, some with new signatures.

### Security

- **Redirects no longer carry the API key off the API's origin.** The JDK HTTP client replays `Authorization` to whatever host a redirect names, and downloads (`raw`, `stream`, archive entries) used a client that followed redirects. API calls now follow a redirect only to the same scheme, host and port as the base URL (GET and HEAD, at most 5), and refuse any other with a `DosyaApiException`.
- **Presigned downloads never follow redirects** and only open `https` links, so a redirecting storage URL cannot make the client fetch another address and return it as the file.
- **Plain-HTTP base URLs are allowed only for an exact loopback host** (`localhost`, `127.0.0.1`, `[::1]`). The check compared a string prefix, so `http://localhost.example.com` or `http://localhost@example.com` passed and would have sent the API key unencrypted to another host. Base URLs with user info are now refused.
- **Share-link protection can no longer be dropped silently.** `CreateShareLinkParams.lockMode(String)` (deprecated) throws `IllegalArgumentException` for a value other than `none`, `view_only` or `full_lock` instead of ignoring it, and `password(null)` / `password("")` throw instead of creating a link without a password.
- **Unlock tokens stay out of logs.** SLF4J lines, the debug callback and `DosyaInterceptor` receive URLs with `ut` and other credential-like query values replaced by `***`.

### Breaking changes

- **Java 11 is now required.** The SDK uses the JDK's `java.net.http` client: `HttpURLConnection` cannot send PATCH, which several endpoints need, and cannot time out a stalled response body. Stay on 0.2.x for Java 8.
- **Default base URL is now `https://api.dosya.dev`.** The old default (`https://dosya.dev`) serves the website, so every call failed.
- `files().unlock(id)` and `folders().unlock(id)` now take a password and return `UnlockGrant`. The old calls always failed (400). Remove a lock with `lock(id, LockMode.NONE)`.
- `files().hide(id)` (no mode, which un-hid the file) is removed; use `hide(id, SetHideParams)`, which sends `targets` instead of the ignored `target_ids`.
- `files().copy(...)` returns `CopiedFile`; `newName` was never honoured and the old `FileDetail` result was always empty.
- `files().getShareLinks/createShareLink/createShareBundle` return `ItemShareLink`, `CreatedShareLink` and `CreatedShareBundle`; `ShareLinkDetail` and `ShareBundleLink` are deprecated.
- `folders().rename()` called the restore endpoint; it now calls `/rename`. `folders().delete()` returns a trash-or-purge `DeleteFolderResult`.
- `folders().create()`: `CreateFolderResponse.getFolder()` returns `CreatedFolder` and `getCreatedFolders()` returns `List<CreatedFolderEntry>` instead of `FolderDetail`, matching the fields the API actually returns.
- `download().getUrl(fileId)` returns `DownloadLink` (url, size, name, region, expiry) from `/download-url` instead of scraping a redirect. Storage errors are `DosyaApiException` with their real status.
- `workspaces().list()` returns `WorkspaceListResponse`; `create()` returns `CreatedWorkspace`; `updateSettings()` takes `WorkspaceSettingsUpdate`; `delete(id)` is replaced by `delete(id, code, confirmName)`; `UpdateWorkspaceParams.defaultRegion()` is removed (the region is fixed at creation).
- `fileRequests().get()` reads `/:id/uploads` and returns `FileRequestWithActivity`; `update()` uses PATCH; `resend(id, recipientId)` takes one recipient; `listUploads()`/`listRecipients()` return the real shapes.
- `shares().list()` rows are `WorkspaceShareLink` (`linkId`, `sharedAt`).
- Search and activity pagination use `SearchPagination` / `ActivityPagination`; activity entries expose `entityType`/`entityId`; `comments().list(ws)` without a target is removed.
- Removed `me().listApiKeys()`, `createApiKey()`, `deleteApiKey()` and their models. Those endpoints require an interactive login and always returned 403 to an API key.
- Retries: POST and PATCH are no longer retried on 5xx, timeouts or network errors (only on a 429 with `Retry-After`); a 429 without `Retry-After` is not retried; trash, purge, restore and move are never retried.
- `UploadParams.region` is deprecated and no longer sent. `upload().resume()` checks that the source size matches the session.

### Fixed

- Multipart uploads could corrupt their session when the first parts raced; the first part is now sent alone.
- `UploadParams.fromFile` and `fromStream` no longer read the whole file into memory; parts are read on demand.
- A failed single-request upload is retried on a fresh session, and only after the server confirms the first attempt did not store the file. `complete` is not repeated while an earlier attempt may still be finishing.
- A JSON response whose body stalls after the headers now times out (`DosyaTimeoutException`).
- A download body that stalls after the headers (`downloadBytes`, `downloadTo`, `downloadStream`, `raw`, `thumbnail`, `archive`, `archiveEntry`) now fails with `DosyaTimeoutException` once no byte arrives for `readTimeout`, instead of blocking indefinitely. Slow but steady downloads are not affected.
- Whole-file downloads check the received length against the size the API announced, so a storage answer that ends early without `Content-Length` is no longer stored as complete.
- `new DosyaClient(...)` no longer fails with `NoClassDefFoundError` when `slf4j-api` is not on the classpath; logging is then disabled.
- Stream uploads (`UploadSource.ofStream`) send their first part through the same status-checked retry as byte and file sources, so a retried first part cannot create a second storage upload.
- A single-request upload refused with `429` and `Retry-After` is repeated on the same session instead of opening a second one; the refusal comes before the server touches the session.
- `files().list()` trash and hidden filters were ignored.
- Workspace settings with digits in their names (`require_2fa`) were sent and read under the wrong key.
- Flags the API returns as `0/1` deserialize into `boolean` fields.
- Every id is encoded as a single path segment and `.`/`..` are rejected, so an id cannot select a different endpoint.

### Added

- `webhooks()` (endpoint management, test, deliveries, redeliver) and `dev.dosya.sdk.webhook.WebhookSignature` for verifying deliveries.
- `team()`, `roles()`, `regions()`, `favourites()`, `remoteDownloads()` (with `waitFor`).
- Files: `getLock`, `getHide`, `batchDelete`, `duplicates`; list gains `dir`, `unlockToken`, `groupId`, `folder` and column sorts; `move` can rename in the same call; share links accept `expiresAt`, `accessMode`, `recipientEmails`, `maxDownloads`.
- Folders: `restore`, `purge`, `children`, `search`, `createBatch`, `getLock`, `getHide`, `hide`, and folder share links.
- Upload: `many`, `batch`, `uploadPart`, `complete`; `UploadSource` (bytes, paths, streams); `sha256`/`computeSha256`, `sourceModifiedAt`/`sourceCreatedAt`, `expectedVersion`, `concurrency`.
- Download: `downloadTo`, `raw`, `thumbnail`, `archive`, `archiveEntries`, `archiveEntry`, `ttl` and byte ranges.
- Workspaces: `getSettings`, `uploadLimits`, `deletePreview`, `requestDeletion`, `transfer`, `leave`. Shares: `update`, `analytics`, `withMe`. File requests: `list`, `addRecipient`, `removeRecipient`. Me: `permissions`, `updateName`, `revokeCurrentKey`.
- `DosyaApiException` exposes `getCode()`, `getDetails()`, `getRetryAfterSeconds()`, `getMethod()`, `getPath()`. New `DosyaTimeoutException` and `DosyaWebhookSignatureException`.
- Options `uploadTimeout`, `readYourWrites` (sends `X-D1-Bookmark` so a read right after a write is consistent) and `httpClient`.
- `LockMode`, `HiddenMode`, `ShareAccessMode` enums.

## [0.2.1] - 2026-04-22

### Changed
- Developer contact updated to Dosya.dev Team <support@dosya.dev>
- Added Support section to README with email and GitHub Issues links

## [0.2.0] - 2026-04-22

### Added
- SLF4J logging support (optional dependency)
- `@Nullable` / `@NotNull` annotations on all public APIs (JetBrains annotations, provided scope)
- `DosyaInterceptor` interface for request/response observability hooks
- Separate `connectTimeout` and `readTimeout` configuration in `DosyaClientOptions`
- Request ID propagation on `DosyaApiException` via `getRequestId()`
- `Automatic-Module-Name: dev.dosya.sdk` in JAR manifest for JPMS compatibility
- Binary compatibility checking via japicmp (configured, skipped until next release)
- Reproducible build configuration
- Comprehensive Javadoc on all public classes and methods
- Test suite with JUnit 5 and MockWebServer

### Changed
- HTTPS is now enforced by default — `baseUrl()` rejects non-HTTPS URLs unless explicitly opted out
- `UploadStatusResponse.hasMultipart()` replaces `isHasMultipart()` (naming fix)
- Retry-After header now supports both delay-seconds and HTTP-date formats

### Fixed
- `CreateFileRequestParams.emails()` now stores a defensive copy of the list

## [0.1.0] - 2025-04-01

### Added
- Initial release of Dosya Java SDK
- File operations: list, get, delete, restore, rename, move, copy, lock/unlock, hide, versions
- Folder operations: create, get, rename, delete, move, tree, lock/unlock
- Upload: single-part and resumable multipart with progress tracking
- Download: URL, bytes, and streaming with version support
- Share links and bundles with password and expiry options
- Workspace management with settings
- File requests with recipient management
- Search across files, folders, shares, and file requests
- Comments with threading support
- Activity log with filtering
- User profile and API key management
- Exponential backoff retry with jitter
- Rate limit handling with Retry-After support
- Configurable timeouts, retries, and debug logging

[0.2.1]: https://github.com/dosya-dev/dosya-java/compare/v0.2.0...v0.2.1
[0.2.0]: https://github.com/dosya-dev/dosya-java/compare/v0.1.0...v0.2.0
[0.1.0]: https://github.com/dosya-dev/dosya-java/releases/tag/v0.1.0
