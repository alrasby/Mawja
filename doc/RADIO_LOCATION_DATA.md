# Radio location data

Local radio requests Android's approximate location. Country lookup uses the bundled Natural Earth map and falls back to Android's geocoder when the coordinates have no unique match. Country selection is available without the location permission. Where a position is available, directory stations in the identified country with coordinates are sorted by distance. Stations with no coordinates remain in the results.

The bundled data comes from Natural Earth 5.1.2 admin-0 map units at 1:50m. Natural Earth makes its map data available in the public domain. The generalized outlines are used for country-level radio discovery. Near a coast or border, the user can select the desired country directly.

- [Source GeoJSON](https://github.com/nvkelso/natural-earth-vector/blob/v5.1.2/geojson/ne_50m_admin_0_map_units.geojson)
- [Natural Earth terms](https://www.naturalearthdata.com/about/terms-of-use/)

Regenerate the asset from the pinned GeoJSON as follows.

```sh
python scripts/generate-radio-boundaries.py ne_50m_admin_0_map_units.geojson app/src/main/assets/radio/country-boundaries.bin
```

## Stream verification — 2026-12-05

A live [Radio Browser country directory](https://de1.api.radio-browser.info/json/countries) snapshot returned 234 country or territory codes with stations. The host-side check requested the same country and station-health fields used by the app, sampled HTTPS streams, and used FFprobe on bounded audio payloads or HLS segments. At least one audio payload was confirmed for 231 codes, including rechecks of China and South Korea and the official HTTPS [ZIZ Radio source](https://zizonline.com/radio/) for Saint Kitts and Nevis. The audited samples did not supply a usable stream for Anguilla, Equatorial Guinea, or Niue. The directory can contain stale or region-limited URLs, so the result describes the sampled streams on this date.

Audio samples were also confirmed for all 45 pre-existing reviewed entries and the six Oman fallback entries. The new ZIZ entry was confirmed separately. These host checks establish that audio bytes arrive from a sampled link. The emulator test requires Media3 to select an audio track and advance playback inside Mawja.

[GitHub Actions run 47484706717](https://github.com/alrasby/mawja/actions/runs/47484706717) passed on source `0436dd03ef5476896247938c8cee84810fcec036`. Android 10 and 15 both passed the manual Oman selection UI check without permission and the approximate Android location check with a simulated network position in Oman. The repository test verified nearest-first ordering inside the selected country, exclusion of another country's entry, and recovery through the third mirror after two HTTP 503 responses. A separate host check passed 22 expected coordinates, an ocean point, and invalid latitude.

On Android 15, Media3 advanced audio playback for at least one station from each of the 23 sampled codes: OM, AE, SA, QA, KW, BH, EG, LB, TN, MA, GB, FR, DE, US, CA, BR, IN, JP, AU, ZA, CN, KR and KN. Results include [Android 10 evidence](https://github.com/alrasby/mawja/actions/runs/47484706717/artifacts/15918430656), [Android 15 evidence](https://github.com/alrasby/mawja/actions/runs/47484706717/artifacts/15918201654) and the [verified debug APK](https://github.com/alrasby/mawja/actions/runs/47484706717/artifacts/15917399483).
