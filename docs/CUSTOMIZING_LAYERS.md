# Customizing Layers

This guide covers how to add, modify, or disable layers in your custom Protomaps basemap builds.

## Table of Contents

- [Architecture Overview](#architecture-overview)
- [Available Layers](#available-layers)
- [Building a Single Layer](#building-a-single-layer)
- [Disabling Layers](#disabling-layers)
- [Modifying Layer Behavior](#modifying-layer-behavior)
- [Adding New Feature Kinds](#adding-new-feature-kinds)
- [Removing Feature Kinds](#removing-feature-kinds)
- [Understanding the Matcher System](#understanding-the-matcher-system)
- [Testing Changes](#testing-changes)
- [Common Customization Examples](#common-customization-examples)

---

## Architecture Overview

The tile generation system is built on [Planetiler](https://github.com/onthegomap/planetiler) and uses a layered architecture:

```
tiles/src/main/java/com/protomaps/basemap/
├── Basemap.java              # Main entry point, registers all layers
├── layers/                   # Individual layer implementations
│   ├── Boundaries.java
│   ├── Buildings.java
│   ├── Earth.java
│   ├── Landcover.java
│   ├── Landuse.java
│   ├── Places.java
│   ├── Pois.java
│   ├── Roads.java
│   ├── Transit.java
│   └── Water.java
├── feature/                  # Shared utilities
│   ├── Matcher.java          # Rule-based feature matching DSL
│   ├── FeatureId.java
│   ├── CountryCoder.java
│   └── QrankDb.java
└── postprocess/              # Post-processing (clipping, merging, etc.)
    └── Clip.java
```

Each layer is responsible for:
1. Processing source features from OSM, Natural Earth, or other data sources
2. Applying rules to determine which features to include
3. Setting attributes like `kind`, `kind_detail`, `min_zoom`
4. Post-processing (merging, filtering by area, etc.)

---

## Available Layers

| Layer | Description | Data Sources |
|-------|-------------|--------------|
| `boundaries` | Administrative boundaries (country, region, county) | OSM, Natural Earth |
| `buildings` | Buildings and address points | OSM |
| `earth` | Land polygons | Natural Earth, OSMCoastline |
| `landcover` | Land cover types (forest, grassland, urban) | Daylight, Natural Earth |
| `landuse` | Land use polygons (parks, industrial, residential) | OSM |
| `places` | Place labels (cities, towns, neighborhoods) | OSM |
| `pois` | Points of interest | OSM |
| `roads` | Roads, railways, paths, ferries | OSM |
| `transit` | Scheduled passenger services (currently empty) | OSM |
| `water` | Water bodies, rivers, ocean | OSM, Natural Earth |

For detailed layer schemas, see [docs.protomaps.com/basemaps/layers](https://docs.protomaps.com/basemaps/layers).

---

## Building a Single Layer

Use the `--layer` flag to build only one layer (useful for testing changes):

```bash
java -jar tiles/target/protomaps-basemap-HEAD-with-deps.jar \
  --area=monaco \
  --layer=roads \
  --output=monaco-roads.pmtiles \
  --download
```

Valid layer values: `boundaries`, `buildings`, `earth`, `landcover`, `landuse`, `places`, `pois`, `roads`, `transit`, `water`

---

## Disabling Layers

To permanently disable a layer, comment out or remove its registration in `Basemap.java`:

```java
// In Basemap.java constructor

// Comment out to disable buildings layer
// if (layer.isEmpty() || layer.equals(Buildings.LAYER_NAME)) {
//   var buildings = new Buildings();
//   registerHandler(buildings);
//   registerSourceHandler("osm", buildings::processOsm);
// }
```

After modifying, rebuild:

```bash
cd tiles && mvn package -DskipTests
```

---

## Modifying Layer Behavior

### Layer Structure

Each layer implements `ForwardingProfile.LayerPostProcessor` and typically has:

1. **`LAYER_NAME`** - Static string identifying the layer
2. **`processOsm()`** - Processes OSM source features
3. **`processNe()`** - Processes Natural Earth features (if applicable)
4. **`postProcess()`** - Post-processing (merging, filtering)
5. **Rule index** - `MultiExpression.Index` for matching features to kinds

### Example: Changing Minimum Zoom

To show residential roads earlier (e.g., at zoom 10 instead of 12):

```java
// In Roads.java, find this rule:
rule(
  with("""
      highway
      residential
      unclassified
      road
      raceway
    """),
  use("kind", "minor_road"),
  use("minZoom", 12),  // Change to 10
  use("minZoomShieldText", 12),
  use("minZoomNames", 14)
),
```

---

## Adding New Feature Kinds

### Step 1: Add a matching rule

In the layer's `MultiExpression.Index`, add a new rule:

```java
// Example: Adding "brewery" kind to Landuse.java
rule(
  with("craft", "brewery"),
  use("kind", "brewery")
),
```

### Step 2: Handle the feature in processOsm()

If needed, add specific handling in `processOsm()`:

```java
if (sf.hasTag("craft", "brewery")) {
  // Custom logic for breweries
}
```

### Step 3: Update tests

Add a test case in the corresponding test file (e.g., `LanduseTest.java`):

```java
@Test
void testBrewery() {
  assertFeatures(15,
    List.of(Map.of("kind", "brewery")),
    processWith("craft", "brewery")
  );
}
```

---

## Removing Feature Kinds

This is a common customization. Here's a real example from commit `546589c` that removed `kind=protected_area`:

### Before (Landuse.java):

```java
rule(
  with("boundary", "protected_area"),
  use("kind", "protected_area")
),
```

### After:

Simply remove or comment out the rule:

```java
// Removed: protected_area caused green areas covering historical city centers
// rule(
//   with("boundary", "protected_area"),
//   use("kind", "protected_area")
// ),
```

### Also remove related tests:

```java
// Remove from LanduseTest.java:
// @Test
// void testFromTagBoundary() {
//   assertFeatures(15,
//     List.of(Map.of("kind", "protected_area")),
//     processWith("boundary", "protected_area")
//   );
// }
```

---

## Understanding the Matcher System

The `Matcher` class provides a DSL for matching OSM tags to output attributes.

### Basic Functions

| Function | Description |
|----------|-------------|
| `rule(...)` | Creates a matching rule with conditions and outputs |
| `with("key")` | Matches features that have this tag |
| `with("key", "value")` | Matches features with this key=value |
| `with("key", "v1", "v2")` | Matches features with key=v1 OR key=v2 |
| `without("key", "value")` | Excludes features with this key=value |
| `use("attr", "value")` | Sets output attribute to literal value |
| `use("attr", fromTag("key"))` | Sets output attribute from source tag |

### Multi-line Syntax

For readability, use text blocks:

```java
rule(
  with("""
      highway
      motorway
      trunk
      primary
    """),
  use("kind", "major_road"),
  use("minZoom", 6)
)
```

This matches `highway=motorway`, `highway=trunk`, or `highway=primary`.

### Rule Priority

Rules are evaluated in order. Later rules override earlier ones:

```java
// First: everything with "highway" gets kind="other"
rule(with("highway"), use("kind", "other")),

// Later: motorways specifically get kind="highway"
rule(with("highway", "motorway"), use("kind", "highway")),
```

---

## Testing Changes

### Run all tests

```bash
cd tiles && mvn test
```

### Run tests for a specific layer

```bash
cd tiles && mvn test -Dtest=LanduseTest
```

### Test file location

```
tiles/src/test/java/com/protomaps/basemap/layers/<Layer>Test.java
```

### Test pattern

```java
@Test
void testMyFeature() {
  assertFeatures(
    15,  // zoom level
    List.of(Map.of("kind", "expected_kind")),
    processWith("osm_tag", "osm_value")
  );
}
```

---

## Common Customization Examples

### 1. Hide POIs below a certain zoom

In `Pois.java`, find the `minZoom` assignments and increase them:

```java
// Before: show parks at zoom 14
} else if (sf.hasTag("leisure", "park")) {
  minZoom = 14;
}

// After: show parks at zoom 15
} else if (sf.hasTag("leisure", "park")) {
  minZoom = 15;
}
```

### 2. Add a new road type

In `Roads.java`, add to `indexHighways`:

```java
rule(
  with("highway", "busway"),
  use("kind", "minor_road"),
  use("kindDetail", "busway"),
  use("minZoom", 12)
),
```

### 3. Change building height quantization

In `Buildings.java`, modify `quantizeVal()` calls in `postProcess()`:

```java
// At zoom 12, round height to nearest 10 meters instead of 20
if (zoom <= 12) {
  height = quantizeVal(height, 10);  // was 20
}
```

### 4. Filter out specific POI types

In `Pois.java`, add an early return in `processOsm()`:

```java
public void processOsm(SourceFeature sf, FeatureCollector features) {
  // Skip fast food restaurants
  if (sf.hasTag("amenity", "fast_food")) {
    return;
  }
  // ... rest of method
}
```

### 5. Change landuse polygon merge behavior

In `Landuse.java`, modify `postProcess()`:

```java
// Merge parks more aggressively at low zooms
if (zoom <= 8) {  // was 6
  return FeatureMerge.mergeNearbyPolygons(items, 3.125, 3.125, 0.5, 0.5);
}
```

---

## Rebuild After Changes

After any Java modifications:

```bash
cd tiles && mvn package -DskipTests
```

Then generate tiles:

```bash
java -jar tiles/target/protomaps-basemap-HEAD-with-deps.jar \
  --area=monaco \
  --output=monaco.pmtiles \
  --download \
  --force
```

---

## Additional Resources

- [Protomaps Basemap Layers Documentation](https://docs.protomaps.com/basemaps/layers)
- [Planetiler Documentation](https://github.com/onthegomap/planetiler)
- [PMTiles CLI](https://docs.protomaps.com/pmtiles/cli)
- [OpenStreetMap Tag Reference](https://wiki.openstreetmap.org/wiki/Map_features)
