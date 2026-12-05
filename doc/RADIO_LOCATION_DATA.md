# Radio location data

Local radio requests Android's approximate location. Country lookup uses the bundled Natural Earth map and falls back to Android's geocoder when the coordinates have no unique match. Country selection is available without the location permission. Where a position is available, directory stations in the identified country with coordinates are sorted by distance. Stations with no coordinates remain in the results.

The bundled data comes from Natural Earth 5.1.2 admin-0 map units at 1:50m. Natural Earth makes its map data available in the public domain. The generalized outlines are used for country-level radio discovery. Near a coast or border, the user can select the desired country directly.

- [Source GeoJSON](https://github.com/nvkelso/natural-earth-vector/blob/v5.1.2/geojson/ne_50m_admin_0_map_units.geojson)
- [Natural Earth terms](https://www.naturalearthdata.com/about/terms-of-use/)

Regenerate the asset from the pinned GeoJSON as follows.

```sh
python scripts/generate-radio-boundaries.py ne_50m_admin_0_map_units.geojson app/src/main/assets/radio/country-boundaries.bin
```
