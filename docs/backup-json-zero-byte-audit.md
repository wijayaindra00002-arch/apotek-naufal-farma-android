# JSON Backup Zero-Byte Guard

## Export safeguards
- Validate the backup envelope and required arrays before serialization.
- Reject empty serialization, zero-byte UTF-8 payloads, and payloads over 25 MiB.
- On Android, decode and validate the JSON object before opening the destination.
- Write with truncate semantics, close the stream, then read the SAF document back.
- Compare persisted byte length and SHA-256 digest before returning `saved: true`.
- Return `verified: true` only after successful read-back verification.
- Browser fallback verifies the generated Blob size before initiating download; it cannot confirm the browser's final download completion.

## Import safeguards
- Android rejects zero-byte documents and non-object JSON before returning data to the WebView.
- Existing WebView import validation still checks the backup envelope/data arrays and product fields before restore.

## Regression coverage
Run `npm run test:backup` for empty serialization, zero-byte Android response, missing read-back verification, successful byte-count verification, and non-empty browser Blob fallback.

## Remaining device validation
Install the Release APK on Android and test SAF save/read on internal storage and a cloud/document provider. Confirm the saved file size in the file manager and perform an import round trip. This device/provider validation cannot be completed by repository CI alone.

## On-device diagnostics update
- Native plugin writes a private app-internal `backup-diagnostics.log` with export request, picker launch, activity callback, stream close, read-back byte count, and failure stage.
- Settings exposes a **Diagnostik backup** action through the native plugin so a device-only test can show the log without ADB.
- SAF export now uses one `openOutputStream(uri, "wt")` owner, closes it, then reads the document back and checks byte count and SHA-256.
- The diagnostic log contains stage names and byte counts only; it does not record backup contents.
- A successful CI build still does not prove device/provider behavior. Install and test on the phone before merge.
