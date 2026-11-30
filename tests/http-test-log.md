# HTTP test log

The following results were pasted by the user from their Mac. They are retained as observations; URLs in the pasted transcript were sometimes auto-rendered as Markdown links, but the intended host/path are clear.

## Vendor host resolution

Date: 2026-11-30

The user's DNS output showed the following A records:

- `zgntec.com` → `43.138.245.26`
- `www.zgntec.com` → `43.138.245.26`
- `admin.zgntec.com` → `43.138.245.26`

WHOIS output showed DNSPod, Inc. as registrar and nameservers `carina.dnspod.net` and `cashews.dnspod.net`.

## APK-derived request contract

Bytecode inspection of the supplied ZRun 2.9.9 APK confirms:

- Method: `POST`.
- URL construction: `https://www.zgntec.com/hy-cloud/app/` + `/upgrade`.
- Resulting path: `/hy-cloud/app//upgrade` (double slash).
- Content type: `Content-type: application/json`.
- JSON keys: `model`, `type`, `version`, `appversion`.
- `type` is literal `OTA`.
- `appversion` is literal `2.9.9` in the analyzed APK.
- `model` and `version` are supplied from app/device context. The exact E05 model value is not yet confirmed.
- The code checks serial number, UI version, and firmware version before sending the request; missing adaptation information produces an explicit preflight error.

The APK request helper uses OkHttp and builds a JSON request body. The trace confirms the request shape, but does not yet establish whether any runtime interceptor adds authentication or other headers.

## Tests

### T01 — HEAD single-slash upgrade route

Intended request:

```http
HEAD https://www.zgntec.com/hy-cloud/app/upgrade
```

Observed: HTTP 404, nginx/1.24.0 (Ubuntu).

Interpretation: route did not resolve for this HEAD request. HEAD behavior alone does not establish GET/POST behavior.

### T02 — HEAD admin preview route with adaptNum=783

Intended request:

```http
HEAD https://admin.zgntec.com/api/v1/common/file/preview?adaptNum=783
```

Observed: HTTP 404, nginx/1.24.0 (Ubuntu). A separate GET to the preview endpoint with no adaptation number returned JSON error code 51: `The AdaptNum field is required`.

Interpretation: preview endpoint requires `adaptNum`; its relationship to the E05 OTA lookup remains unproven.

### T03 — GET upgrade route without parameters

Timestamp: 2026-11-30 17:28:28 GMT

```http
GET https://www.zgntec.com/hy-cloud/app/upgrade
Accept: application/json
```

Observed: HTTP 404. Response JSON:

```json
{
  "timestamp": "2026-11-30T17:28:28.725+00:00",
  "status": 404,
  "error": "Not Found",
  "path": "/hy-cloud/app/upgrade"
}
```

### T04 — GET base path

Timestamp: 2026-11-30 17:28:59 GMT

```http
GET https://www.zgntec.com/hy-cloud/app/
Accept: application/json
```

Observed: HTTP 404. Response JSON path: `/hy-cloud/app/`.

### T05 — GET with query parameters

Timestamp: 2026-11-30 17:32:19 GMT

```http
GET https://www.zgntec.com/hy-cloud/app/upgrade?model=E05&type=OTA&version=V11.1.0.9_260713&appversion=2.9.9
Accept: application/json
```

Observed: HTTP 404. This is not the APK's request method or route shape.

### T06 — POST JSON to single-slash path

Timestamp: 2026-11-30 17:34:38 GMT

```http
POST https://www.zgntec.com/hy-cloud/app/upgrade
Accept: application/json
Content-Type: application/json

{
  "model": "E05",
  "type": "OTA",
  "version": "V11.1.0.9_260713",
  "appversion": "2.9.9"
}
```

Observed: HTTP 404. This did not reproduce the APK's double-slash URL.

### T07 — POST JSON to double-slash path

Timestamp: 2026-11-30 17:44:25 GMT

```http
POST https://www.zgntec.com/hy-cloud/app//upgrade
Accept: application/json
Content-Type: application/json

{
  "model": "E05",
  "type": "OTA",
  "version": "V11.1.0.9_260713",
  "appversion": "2.9.9"
}
```

Observed: HTTP 200, Content-Type `text/plain;charset=utf-8`, response body:

```
非法请求：/hy-cloud/app//upgrade
```

Translation: “Illegal request: /hy-cloud/app//upgrade”.

Interpretation: this is an application rejection, not a successful API response and not a firmware download. The path shape and HTTP method match the APK trace, but the test's `model` value remains provisional and runtime headers/interceptors have not yet been fully verified.

## Test conclusion

None of T01–T07 retrieved a firmware URL. Do not repeat these requests unchanged. The next useful step is to resolve the E05 model/adaptation data and inspect the APK's runtime request interceptors/configuration, rather than guessing more endpoint variants.

## Reproducibility guidance

For future tests, capture full request and response with a command such as:

```bash
curl --include --verbose --request POST \
  --header 'Content-Type: application/json' \
  --data-binary @request.json \
  'https://HOST/EXACT/PATH'
```

Before sending, populate `request.json` only from the verified APK request builder. Redact tokens or personal identifiers before committing logs.
