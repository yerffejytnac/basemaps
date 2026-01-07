# Build Commands

## Prerequisites

- Java 21+
- Maven

## Building the Tiles JAR

From the repository root:

```bash
cd tiles
mvn package -DskipTests
```

This produces:
- `tiles/target/protomaps-basemap-HEAD.jar` - core jar
- `tiles/target/protomaps-basemap-HEAD-with-deps.jar` - fat jar with all dependencies (use this one)

## Generating PMTiles

### Basic usage with Geofabrik area

```bash
java -jar tiles/target/protomaps-basemap-HEAD-with-deps.jar \
  --area=monaco \
  --download
```

### From local OSM extract

```bash
java -jar tiles/target/protomaps-basemap-HEAD-with-deps.jar \
  --osm-path=data/sources/us.osm.pbf \
  --output=us.pmtiles \
  --download \
  --force
```

### With GeoJSON clipping

Clip tiles to a GeoJSON polygon boundary:

```bash
java -jar tiles/target/protomaps-basemap-HEAD-with-deps.jar \
  --osm-path=data/sources/us.osm.pbf \
  --clip=us.geojson \
  --output=us.pmtiles \
  --download \
  --force
```

### Tight clipping (no buffer)

By default, clipping adds a small buffer around the geometry. To clip exactly to the GeoJSON boundary:

```bash
java -jar tiles/target/protomaps-basemap-HEAD-with-deps.jar \
  --osm-path=data/sources/us.osm.pbf \
  --clip=us.geojson \
  --clip-buffer=false \
  --output=us.pmtiles \
  --download \
  --force
```

## CLI Options

| Option | Description | Default |
|--------|-------------|---------|
| `--area=<name>` | Geofabrik area name to download | `monaco` |
| `--osm-path=<path>` | Path to existing OSM extract file | - |
| `--output=<path>` | Output file path (e.g., output.pmtiles) | `<area>.pmtiles` |
| `--maxzoom=<n>` | Maximum zoom level | `15` |
| `--layer=<name>` | Process only a single layer | all layers |
| `--clip=<path>` | GeoJSON file path to clip tileset | - |
| `--clip-buffer=<bool>` | Add buffer around clip geometry | `true` |
| `--download` | Automatically download input sources | - |
| `--force` | Overwrite existing output file | - |

For a complete list of Planetiler options, see: https://github.com/onthegomap/planetiler#usage
