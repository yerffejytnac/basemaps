package com.protomaps.basemap.layers;

import static com.onthegomap.planetiler.TestUtils.newPolygon;

import com.onthegomap.planetiler.FeatureCollector;
import com.onthegomap.planetiler.reader.SimpleFeature;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class DivisionsTest extends LayerTest {

  private final Divisions divisions = new Divisions();

  private FeatureCollector processOverture(Map<String, Object> tags) {
    var feature = SimpleFeature.create(
      newPolygon(0, 0, 0, 1, 1, 1, 0, 0),
      tags,
      "overture_divisions",
      null,
      0
    );
    var collector = featureCollectorFactory.get(feature);
    divisions.processOverture(feature, collector);
    return collector;
  }

  private Map<String, Object> baseTags(String subtype) {
    Map<String, Object> tags = new HashMap<>();
    tags.put("country", "US");
    tags.put("class", "land");
    tags.put("subtype", subtype);
    tags.put("division_id", "08abc123");
    tags.put("region", "US-IL");
    tags.put("names", Map.of("primary", "Test Area"));
    return tags;
  }

  @Test
  void testCounty() {
    assertFeatures(15,
      List.of(Map.of(
        "kind", "county",
        "name", "Test Area",
        "division_id", "08abc123",
        "region", "US-IL"
      )),
      processOverture(baseTags("county"))
    );
  }

  @Test
  void testLocality() {
    assertFeatures(15,
      List.of(Map.of(
        "kind", "locality",
        "name", "Test Area"
      )),
      processOverture(baseTags("locality"))
    );
  }

  @Test
  void testMacrohood() {
    assertFeatures(15,
      List.of(Map.of(
        "kind", "macrohood",
        "name", "Test Area"
      )),
      processOverture(baseTags("macrohood"))
    );
  }

  @Test
  void testNeighborhood() {
    assertFeatures(15,
      List.of(Map.of(
        "kind", "neighborhood",
        "name", "Test Area"
      )),
      processOverture(baseTags("neighborhood"))
    );
  }

  @Test
  void testMicrohood() {
    assertFeatures(15,
      List.of(Map.of(
        "kind", "microhood",
        "name", "Test Area"
      )),
      processOverture(baseTags("microhood"))
    );
  }

  @Test
  void testFilterNonUS() {
    Map<String, Object> tags = baseTags("county");
    tags.put("country", "CA"); // Canada
    assertFeatures(15, List.of(), processOverture(tags));
  }

  @Test
  void testFilterMaritimeClass() {
    Map<String, Object> tags = baseTags("county");
    tags.put("class", "maritime");
    assertFeatures(15, List.of(), processOverture(tags));
  }

  @Test
  void testFilterUnsupportedSubtype() {
    Map<String, Object> tags = baseTags("country");
    assertFeatures(15, List.of(), processOverture(tags));
  }

  @Test
  void testFilterRegionSubtype() {
    Map<String, Object> tags = baseTags("region");
    assertFeatures(15, List.of(), processOverture(tags));
  }

  @Test
  void testNullSubtype() {
    Map<String, Object> tags = new HashMap<>();
    tags.put("country", "US");
    tags.put("class", "land");
    tags.put("division_id", "08abc123");
    // No subtype
    assertFeatures(15, List.of(), processOverture(tags));
  }

  @Test
  void testMissingNames() {
    Map<String, Object> tags = new HashMap<>();
    tags.put("country", "US");
    tags.put("class", "land");
    tags.put("subtype", "county");
    tags.put("division_id", "08abc123");
    tags.put("region", "US-IL");
    // No names

    assertFeatures(15,
      List.of(Map.of(
        "kind", "county",
        "division_id", "08abc123"
      )),
      processOverture(tags)
    );
  }
}
