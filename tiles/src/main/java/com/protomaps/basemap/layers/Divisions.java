package com.protomaps.basemap.layers;

import com.onthegomap.planetiler.FeatureCollector;
import com.onthegomap.planetiler.FeatureMerge;
import com.onthegomap.planetiler.ForwardingProfile;
import com.onthegomap.planetiler.VectorTile;
import com.onthegomap.planetiler.geo.GeometryException;
import com.onthegomap.planetiler.reader.SourceFeature;
import com.protomaps.basemap.feature.FeatureId;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Divisions layer for Overture Maps division_area polygons.
 *
 * Provides administrative boundary polygons for choropleth rendering,
 * containment checks, and administrative area visualization.
 *
 * Data source: Overture Maps division_area (GeoParquet)
 * Supported subtypes: county, locality, borough, macrohood, neighborhood, microhood
 */
@SuppressWarnings("java:S1192")
public class Divisions implements ForwardingProfile.LayerPostProcessor {

  public static final String LAYER_NAME = "divisions";

  // Supported subtypes for US administrative boundaries
  // Note: Overture classifies NYC boroughs as 'locality', not 'borough'
  private static final Set<String> SUBTYPES = Set.of(
    "county",
    "locality",
    "macrohood",
    "neighborhood",
    "microhood"
  );

  // Zoom level mappings per subtype
  private static final Map<String, Integer> MIN_ZOOM = Map.of(
    "county", 4,
    "locality", 8,
    "macrohood", 11,
    "neighborhood", 12,
    "microhood", 13
  );

  @Override
  public String name() {
    return LAYER_NAME;
  }

  /**
   * Process Overture Maps division_area features from GeoParquet source.
   */
  public void processOverture(SourceFeature sf, FeatureCollector features) {
    if (!sf.canBePolygon()) {
      return;
    }

    // Filter: US only
    String country = sf.getString("country");
    if (!"US".equals(country)) {
      return;
    }

    // Filter: land class only (not maritime)
    String featureClass = sf.getString("class");
    if (!"land".equals(featureClass)) {
      return;
    }

    // Filter: supported subtypes only
    String subtype = sf.getString("subtype");
    if (subtype == null || !SUBTYPES.contains(subtype)) {
      return;
    }

    // Extract attributes from Overture schema
    // Names in Overture are stored as a struct with "primary" field
    Object namesObj = sf.getTag("names");
    String name = null;
    if (namesObj instanceof Map) {
      @SuppressWarnings("unchecked")
      Map<String, Object> names = (Map<String, Object>) namesObj;
      Object primaryName = names.get("primary");
      if (primaryName != null) {
        name = primaryName.toString();
      }
    }

    String divisionId = sf.getString("division_id");
    String region = sf.getString("region"); // ISO 3166-2 code (e.g., "US-IL")

    // Get min zoom for this subtype
    int minZoom = MIN_ZOOM.getOrDefault(subtype, 10);

    features.polygon(this.name())
      .setId(FeatureId.create(sf))
      .setAttr("kind", subtype)
      .setAttr("name", name)
      .setAttr("division_id", divisionId)
      .setAttr("region", region)
      .setZoomRange(minZoom, 15)
      .setMinPixelSize(0)
      .setMinZoom(minZoom);
  }

  @Override
  public List<VectorTile.Feature> postProcess(int zoom, List<VectorTile.Feature> items) throws GeometryException {
    // At lower zooms, merge nearby polygons to reduce tile size
    if (zoom <= 6) {
      return FeatureMerge.mergeNearbyPolygons(items, 3.125, 3.125, 0.5, 0.5);
    }
    return items;
  }
}
