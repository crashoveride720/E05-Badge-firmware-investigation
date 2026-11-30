# HTTP test log

The following results were pasted by the user from their Mac. They are retained as observations; URLs in the pasted transcript were sometimes auto-rendered as Markdown links, but the intended host/path are clear.

## Vendor host resolution

Date: 2026-11-30

The user's DNS output showed the following A records:

- `zgntec.com` → `43.138.245.26`
- `www.zgntec.com` → `43.138.245.26`
- `admin.zgntec.com` → `43.138.245.26`

WHOIS output showed DNSPod, Inc. as registrar and nameservers `carina.dnspod.net` and `cashews.dnspod.net`.

## Tests

### T01 — HEAD single-slash upgrade route

Intended request:

```http
HEAD https://www.zgntec.com/hy-cloud/app/upgrade
```

Observed: HTTP 404, nginx/1.24.0 (Ubuntu).

Interpretation: route did not resolve for this HEAD request. HEAD behavior alone does not establish GET/POST behavior.

### T02 — HEAD admin preview route without adaptation number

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

Observed: HTTP 404. Response JSON path: `/hy-cloud/app/upgrade`.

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

Observed: HTTP 404. Response JSON path: `/hy-cloud/app/upgrade`.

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

Interpretation: this is an application rejection, not a successful API response and not a firmware download.

## Test conclusion

None of T01–T07 retrieved a firmware URL. In particular, T05–T07 should not be repeated unchanged.

## Reproducibility guidance

For future tests, capture full request and response with a command such as:

```bash
curl --include --verbose --request POST \
  --header 'Accept: application/json' \
  --header 'Content-Type: application/json' \
  --data-binary @request.json \
  'https://HOST/EXACT/PATH'
```

Before sending, populate `request.json` only from the verified APK request builder. Redact tokens or personal identifiers before committing logs.
