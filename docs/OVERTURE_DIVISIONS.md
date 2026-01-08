# Overture Maps Divisions Layer

This guide covers how to use the Overture Maps `divisions` layer for administrative boundary polygons, including data acquisition, customization, and styling for choropleth maps.

## Table of Contents

- [Overview](#overview)
- [Use Cases](#use-cases)
- [Data Source](#data-source)
- [Layer Schema](#layer-schema)
- [Data Acquisition](#data-acquisition)
- [Building with Divisions](#building-with-divisions)
- [Customization](#customization)
- [Styling for Choropleth Maps](#styling-for-choropleth-maps)

---

## Overview

The `divisions` layer provides administrative boundary polygons from Overture Maps Foundation's division_area dataset. These polygons represent administrative areas like counties, cities, boroughs, and neighborhoods in the United States.

Unlike the existing `boundaries` layer (which provides boundary lines), the `divisions` layer provides filled polygon geometries suitable for:

- Choropleth map rendering
- Point-in-polygon containment checks
- Administrative area fill styling
- Data aggregation by region

---

## Use Cases

### Choropleth Maps

Display data aggregated by administrative region with colored fills:

```javascript
map.addLayer({
  id: 'county-choropleth',
  type: 'fill',
  source: 'protomaps',
  'source-layer': 'divisions',
  filter: ['==', ['get', 'kind'], 'county'],
  paint: {
    'fill-color': [
      'interpolate',
      ['linear'],
      ['get', 'population_density'],
      0, '#f7fbff',
      100, '#6baed6',
      1000, '#08306b'
    ],
    'fill-opacity': 0.7
  }
});
```

### Containment Checks

Use division polygons for reverse geocoding or point-in-polygon queries:

```javascript
// Find which neighborhood contains a point
const features = map.queryRenderedFeatures(point, {
  layers: ['neighborhoods'],
  filter: ['==', ['get', 'kind'], 'neighborhood']
});
```

### Administrative Boundaries with Fill

Combine with the `boundaries` layer for complete administrative styling:

```javascript
// Fill layer from divisions
map.addLayer({
  id: 'county-fill',
  type: 'fill',
  source: 'protomaps',
  'source-layer': 'divisions',
  filter: ['==', ['get', 'kind'], 'county'],
  paint: { 'fill-color': '#eee', 'fill-opacity': 0.3 }
});

// Boundary lines from boundaries layer
map.addLayer({
  id: 'county-line',
  type: 'line',
  source: 'protomaps',
  'source-layer': 'boundaries',
  filter: ['==', ['get', 'kind'], 'county'],
  paint: { 'line-color': '#999', 'line-width': 1 }
});
```

---

## Data Source

| Property | Value |
|----------|-------|
| Provider | [Overture Maps Foundation](https://overturemaps.org/) |
| Release | `2025-12-17.0` |
| Feature Type | `division_area` |
| Format | GeoParquet |
| License | ODbL (derived from OpenStreetMap and geoBoundaries) |
| S3 Location | `s3://overturemaps-us-west-2/release/2025-12-17.0/theme=divisions/type=division_area/*` |

### Available Subtypes in Overture

The Overture `2025-12-17.0` release contains the following subtypes globally:

| Subtype | Global Count | Description |
|---------|--------------|-------------|
| `country` | 378 | Largest unit of independent sovereignty |
| `dependency` | 105 | Territories dependent on a parent country (e.g., Puerto Rico) |
| `region` | 4,754 | States, provinces (first-level subdivision) |
| `localadmin` | 21,248 | Local administrative areas (common in Europe) |
| `county` | 39,797 | Second-level administrative subdivision |
| `locality` | 563,985 | Cities, towns, and populated places |
| `macrohood` | 44,452 | Super-neighborhoods |
| `neighborhood` | 307,832 | Standard neighborhoods |
| `microhood` | 80,980 | Mini-neighborhoods within neighborhoods |

### Subtypes Included by Default

The layer includes the following subtypes by default (can be customized):

| Subtype | US Count | Examples |
|---------|----------|----------|
| `county` | 3,134 | Cook County, IL; Los Angeles County, CA |
| `locality` | 31,661 | Chicago, Los Angeles, Brooklyn, Manhattan |
| `macrohood` | 847 | South Chicago, Chicago Lawn |
| `neighborhood` | 21,467 | Wicker Park, Venice Beach |
| `microhood` | 1,045 | Small, hyperlocal areas |

> **Note**: NYC boroughs (Brooklyn, Queens, Manhattan, The Bronx, Staten Island) are classified as `locality` in Overture, not as a separate `borough` subtype. The `borough` subtype exists in Overture's schema but has no data in the current release.

### Coverage

- **Country**: United States only (ISO 3166-1: `US`)
- **Territories**: Includes Puerto Rico, Hawaii, Alaska, and US territories
- **Class**: Land boundaries only (not maritime)

---

## Layer Schema

| Attribute | Type | Description |
|-----------|------|-------------|
| `kind` | string | Subtype: `county`, `locality`, `macrohood`, `neighborhood`, `microhood` |
| `name` | string | Primary name from Overture (e.g., "Cook County", "Wicker Park") |
| `division_id` | string | Overture GERS ID for linking to other Overture data |
| `region` | string | ISO 3166-2 subdivision code (e.g., `US-IL`, `US-CA`) |

### Zoom Levels

Features appear at different zoom levels based on their subtype:

| Subtype | Min Zoom | Max Zoom | Rationale |
|---------|----------|----------|-----------|
| `county` | 4 | 15 | Large areas visible at state level |
| `locality` | 8 | 15 | Cities visible at metro level |
| `macrohood` | 11 | 15 | Super-neighborhoods at district level |
| `neighborhood` | 12 | 15 | Standard neighborhoods at local level |
| `microhood` | 13 | 15 | Very small areas at street level |

---

## Data Acquisition

The Overture divisions dataset is approximately 6.4GB globally. For US-only builds, pre-filter the data to reduce file size and processing time.

### Option A: DuckDB (Recommended)

DuckDB can query Overture data directly from S3 and filter to US-only:

```sql
-- Install required extensions
INSTALL spatial;
INSTALL httpfs;
LOAD spatial;
LOAD httpfs;

-- Set AWS region and anonymous access for public S3 bucket
SET s3_region='us-west-2';
SET s3_access_key_id='';
SET s3_secret_access_key='';

-- Export US divisions to local parquet file
COPY (
  SELECT *
  FROM read_parquet(
    's3://overturemaps-us-west-2/release/2025-12-17.0/theme=divisions/type=division_area/*',
    filename=true,
    hive_partitioning=1
  )
  WHERE country = 'US'
    AND class = 'land'
    AND subtype IN ('county', 'locality', 'macrohood', 'neighborhood', 'microhood')
) TO 'data/sources/overture-divisions.parquet';
```

### Option B: Overture Maps Python CLI

Use the official Overture Maps CLI to download with a bounding box:

```bash
# Install the CLI
pip install overturemaps

# Download US division areas (bounding box covers continental US + territories)
overturemaps download \
  --bbox=-180,18,-65,72 \
  -f geoparquet \
  --type=division_area \
  -o data/sources/overture-divisions.parquet
```

Note: The CLI method downloads all data in the bounding box, so you may need to post-filter for US-only.

### Option C: AWS CLI + DuckDB

For very large datasets, download first then filter:

```bash
# Download all division_area parquet files
aws s3 sync \
  s3://overturemaps-us-west-2/release/2025-12-17.0/theme=divisions/type=division_area/ \
  ./overture-raw/ \
  --no-sign-request

# Then filter with DuckDB
duckdb -c "
  COPY (
    SELECT * FROM read_parquet('./overture-raw/*.parquet')
    WHERE country = 'US' AND class = 'land'
  ) TO 'data/sources/overture-divisions.parquet';
"
```

---

## Building with Divisions

### Prerequisites

1. Build the tiles JAR:

```bash
cd tiles
mvn package -DskipTests
```

2. Place the Overture divisions parquet file at:

```
data/sources/overture-divisions.parquet
```

### Full Build with Divisions

```bash
java -jar tiles/target/protomaps-basemap-HEAD-with-deps.jar \
  --area=us \
  --output=us-with-divisions.pmtiles \
  --download \
  --force
```

### Build Divisions Layer Only

For testing or creating a separate overlay:

```bash
java -jar tiles/target/protomaps-basemap-HEAD-with-deps.jar \
  --area=us \
  --layer=divisions \
  --output=us-divisions.pmtiles \
  --download \
  --force
```

### Build with Clip Geometry

Clip to a specific region using a GeoJSON boundary:

```bash
java -jar tiles/target/protomaps-basemap-HEAD-with-deps.jar \
  --osm-path=data/sources/chicago.osm.pbf \
  --clip=tiles/chicago.geojson \
  --output=chicago.pmtiles \
  --download \
  --force
```

---

## Customization

### Adding or Removing Subtypes

Edit `tiles/src/main/java/com/protomaps/basemap/layers/Divisions.java`:

```java
// Current default subtypes
private static final Set<String> SUBTYPES = Set.of(
  "county",
  "locality",
  "macrohood",
  "neighborhood",
  "microhood"
);

// To add 'region' (US states) and 'localadmin':
private static final Set<String> SUBTYPES = Set.of(
  "region",      // Added - US states
  "localadmin",  // Added - local administrative areas
  "county",
  "locality",
  "macrohood",
  "neighborhood",
  "microhood"
);

// Also add the zoom level mappings:
private static final Map<String, Integer> MIN_ZOOM = Map.of(
  "region", 2,      // States visible very early
  "localadmin", 6,  // Local admin areas
  "county", 4,
  "locality", 8,
  "macrohood", 11,
  "neighborhood", 12,
  "microhood", 13
);
```

If you add subtypes, also update the DuckDB query to include them when downloading data:

```sql
AND subtype IN ('region', 'localadmin', 'county', 'locality', 'macrohood', 'neighborhood', 'microhood')
```

After changes, rebuild:

```bash
cd tiles && mvn package -DskipTests
```

### Adjusting Zoom Levels

To show neighborhoods earlier (zoom 10 instead of 12):

```java
private static final Map<String, Integer> MIN_ZOOM = Map.of(
  "county", 4,
  "locality", 8,
  "borough", 10,
  "macrohood", 10,      // Changed from 11
  "neighborhood", 10,   // Changed from 12
  "microhood", 11       // Changed from 13
);
```

### Adding Additional Attributes

To include population or other Overture attributes:

```java
public void processOverture(SourceFeature sf, FeatureCollector features) {
  // ... existing filters ...

  // Extract additional attributes
  Long population = sf.getLong("population");

  features.polygon(LAYER_NAME)
    .setAttr("kind", subtype)
    .setAttr("name", name)
    .setAttr("division_id", divisionId)
    .setAttr("region", region)
    .setAttr("population", population)  // Added
    .setZoomRange(minZoom, 15)
    .setMinPixelSize(1.0);
}
```

---

## Styling for Choropleth Maps

### MapLibre GL JS Example

```javascript
// Add the PMTiles source
const protocol = new pmtiles.Protocol();
maplibregl.addProtocol('pmtiles', protocol.tile);

const map = new maplibregl.Map({
  container: 'map',
  style: {
    version: 8,
    sources: {
      protomaps: {
        type: 'vector',
        url: 'pmtiles://us-with-divisions.pmtiles'
      }
    },
    layers: [
      // County choropleth layer
      {
        id: 'county-fill',
        type: 'fill',
        source: 'protomaps',
        'source-layer': 'divisions',
        filter: ['==', ['get', 'kind'], 'county'],
        paint: {
          'fill-color': '#4a90d9',
          'fill-opacity': 0.3
        }
      },
      // County boundaries
      {
        id: 'county-outline',
        type: 'line',
        source: 'protomaps',
        'source-layer': 'divisions',
        filter: ['==', ['get', 'kind'], 'county'],
        paint: {
          'line-color': '#2d5a87',
          'line-width': 1
        }
      },
      // Neighborhood fills (higher zoom)
      {
        id: 'neighborhood-fill',
        type: 'fill',
        source: 'protomaps',
        'source-layer': 'divisions',
        filter: ['==', ['get', 'kind'], 'neighborhood'],
        minzoom: 12,
        paint: {
          'fill-color': '#e8a838',
          'fill-opacity': 0.2
        }
      }
    ]
  }
});
```

### Data-Driven Choropleth

Join external data by `division_id` or `name`:

```javascript
// Assuming you have a data object with values by region
const dataByRegion = {
  'Cook County': 5200000,
  'Lake County': 700000,
  // ...
};

map.addLayer({
  id: 'population-choropleth',
  type: 'fill',
  source: 'protomaps',
  'source-layer': 'divisions',
  filter: ['==', ['get', 'kind'], 'county'],
  paint: {
    'fill-color': [
      'case',
      ['has', ['get', 'name'], ['literal', dataByRegion]],
      [
        'interpolate',
        ['linear'],
        ['get', ['get', 'name'], ['literal', dataByRegion]],
        0, '#f7fbff',
        1000000, '#6baed6',
        5000000, '#08306b'
      ],
      '#ccc'  // Default for missing data
    ],
    'fill-opacity': 0.7
  }
});
```

---

## Additional Resources

- [Overture Maps Divisions Guide](https://docs.overturemaps.org/guides/divisions/)
- [division_area Schema Reference](https://docs.overturemaps.org/schema/reference/divisions/division_area/)
- [Protomaps Basemap Layers Documentation](https://docs.protomaps.com/basemaps/layers)
- [DuckDB Spatial Extension](https://duckdb.org/docs/extensions/spatial.html)
- [Overture Maps Python CLI](https://github.com/OvertureMaps/overturemaps-py)
