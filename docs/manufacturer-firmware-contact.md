# E05 manufacturer firmware acquisition contact

Updated: 2026-11-30

## Verified manufacturer identity and public contact

The FCC equipment authorization record for FCC ID `2BTHH-E05` identifies the applicant / grantee as **Shenzhen Leyouzhichuang Technology Co., Ltd.** The record lists the responsible party as **Weizhen Lin**, with the following contact details:

- Email: `422859024@qq.com`
- Phone: `+86 183 1603 3956` (FCC listing also shows +8618316033956)
- Filed address: Room 202, Workshop 2, Zhida Industrial Park, No. 4, Longping West Road, Shengping Community, Longcheng Sub-district, Longgang District, Shenzhen, China.

Source: https://fccid.io/2BTHH-E05

The same email and company identity appear in an FCC filing for the manufacturer's E01 electronic badge. This is corroboration of the manufacturer's published contact, not evidence that E01 firmware is compatible with E05.

## Firmware availability check

The public E05 FCC record exposes regulatory exhibits (user manuals, photos, test reports, and attestation documents). It does not list a firmware image or firmware download URL.

The ZRun application publisher / OTA service and the E05 FCC grantee are distinct entities in the evidence already recorded in `findings.md`. The manufacturer is therefore a direct acquisition lead independent of the unresolved ZRun OTA endpoint.

## Recommended direct request

Ask the manufacturer for the original E05 firmware image corresponding to the device's currently reported version `V11.1.0.9_260713`, and request:
- the OTA firmware binary as a downloadable file or direct HTTPS URL;
- the exact target hardware/model revision and supported current firmware versions;
- the firmware filename and format;
- SHA-256 checksum and file size;
- confirmation whether the image is the badge OTA firmware (not UI assets or a phone application package).

Do not accept an E01, E87, N88, or other model image as an E05 image without explicit written confirmation of hardware and firmware compatibility.

## Status

This contact is a verified manufacturer lead. No message has been sent, no response has been received, and no firmware binary has been obtained through this route.


## Additional manufacturer declaration located 2026-11-30

A newly indexed EU Declaration of Conformity dated **2026-11-28** identifies the product family as electronic badge models `E05, E05S, E05PRO, E05A, E05B`, names **Shenzhen LeYou Zhichuang Technology Co., Ltd.** as manufacturer, and names **Oversea Walkers** as the authorised representative at:

229 Rue Saint-Honoré, Paris, France 75001.

Source: https://pdfhost.io/es-ES/v/JE38LJP6qA_E05

The representative's public contact page lists:
- `ip@overseawalker.com`
- `janicemoretip@163.com`

Source: https://overseawalkers.com/index.php/contact/

This adds a second legitimate contact route: the authorised representative named in the manufacturer's declaration. It does not establish that the representative hosts firmware or has a firmware binary. No firmware URL was found in the declaration or contact page.
