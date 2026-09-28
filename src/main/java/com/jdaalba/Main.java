package com.jdaalba;

import java.io.File;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVRecord;
import tools.jackson.databind.ObjectMapper;

public class Main {

  public static void main(String[] args) throws Exception {
    var localizaciones = parseLocalizaciones();
    var tiendas = parseTiendas();
    var result = group().stream()
        .map(g -> toResult(g, localizaciones, tiendas))
        .map(p -> {
          var map = new java.util.LinkedHashMap<String, Object>(p.left());
          map.put("horas", p.right());
          return map;
        })
        .toList();
    var json = MAPPER.writerWithDefaultPrettyPrinter().writeValueAsString(result);
    System.out.println(json);
    System.out.printf("%nTotal grupos: %d%n", result.size());
    MAPPER.writerWithDefaultPrettyPrinter()
        .writeValue(new File("src/main/resources/result.json"), result);
  }

  private static final ObjectMapper MAPPER = new ObjectMapper();

  public static Pair<Map<String, String>, List<String>> toResult(
      List<BlockingConfig> group,
      Map<String, String> localizaciones,
      Map<String, String> tiendas) {
    var horas = group.stream()
        .map(c -> c.fechaSiguienteEjecucion().replaceAll("\\d{4}-\\d{2}-\\d{2} (\\d{2}:\\d{2}:\\d{2}).*", "$1"))
        .distinct()
        .toList();
    return new Pair<>(toMap(group, localizaciones, tiendas), horas);
  }

  public static Map<String, String> toMap(
      List<BlockingConfig> group,
      Map<String, String> localizaciones,
      Map<String, String> tiendas) {
    var first = group.get(0);
    var blockConfigs = group.stream()
        .map(Main::format)
        .collect(Collectors.joining(";"));
    return Map.of(
        "ACTIVE",                  "true",
        "BLOCK_CONFIGS",           blockConfigs,
        "ORIGIN_LOCATION_ID",      localizaciones.getOrDefault(first.origen(), first.origen()),
        "STOCK_LOCATION_ID",       localizaciones.getOrDefault(first.origen(), first.origen()),
        "MARKET_ID",               tiendas.getOrDefault(first.mercado(), first.mercado()),
        "DESTINATION_LOCATION_ID", first.destino().replaceAll(".+-(\\d+)", "$1")
    );
  }

  public static Map<String, String> parseLocalizaciones() throws Exception {
    return parseLookup("localizaciones.csv", "COD_STOCK_LOCATION", "STOCK_LOCATION_ID");
  }

  public static Map<String, String> parseTiendas() throws Exception {
    return parseLookup("tiendas.csv", "COD_ONLINE_STORE", "MARKET_ID");
  }

  private static Map<String, String> parseLookup(String resource, String keyCol, String valueCol)
      throws Exception {
    var stream = Main.class.getClassLoader().getResourceAsStream(resource);
    if (stream == null) {
      throw new IllegalStateException("CSV file not found in classpath: " + resource);
    }
    var format = CSVFormat.DEFAULT.builder()
        .setHeader()
        .setSkipHeaderRecord(true)
        .setTrim(true)
        .build();
    var result = new java.util.HashMap<String, String>();
    try (var reader = new InputStreamReader(stream, StandardCharsets.UTF_8);
         var parser = format.parse(reader)) {
      for (CSVRecord record : parser) {
        result.put(record.get(keyCol), record.get(valueCol));
      }
    }
    return result;
  }

  public static Collection<List<BlockingConfig>> group() throws Exception {
    return parse().stream()
        .collect(Collectors.groupingBy(c -> new GroupKey(
            c.cadena(),
            c.mercado(),
            c.origen(),
            c.destino()
        )))
        .values();
  }

  public static List<BlockingConfig> parse() throws Exception {
    var resource = Main.class.getClassLoader()
        .getResourceAsStream("configuraciones gestor bloqueos ZH.csv");

    if (resource == null) {
      throw new IllegalStateException("CSV file not found in classpath");
    }

    var format = CSVFormat.DEFAULT.builder()
        .setHeader()
        .setSkipHeaderRecord(true)
        .setTrim(true)
        .build();

    var configs = new ArrayList<BlockingConfig>();
    try (var reader = new InputStreamReader(resource, StandardCharsets.UTF_8);
         var parser = format.parse(reader)) {

      for (CSVRecord record : parser) {
        configs.add(fromRecord(record));
      }
    }
    return configs;
  }

  public static String format(BlockingConfig config) {
    var tipoProducto = switch (config.descripcion()) {
      case "Calzado" -> "2";
      case "Hogar"   -> "5";
      default -> throw new IllegalArgumentException("Tipo de producto desconocido: " + config.descripcion());
    };
    var codigos  = String.join("|", config.codigosBloqueo());
    var origenes = String.join("|", config.origenesBloqueo());
    return tipoProducto + ":" + codigos + ":" + origenes;
  }

  private static BlockingConfig fromRecord(CSVRecord r) {
    var codigos = Arrays.stream(r.get("DESCRIPCION_CODIGOS_BLOQUEO").split(","))
        .map(String::trim)
        .filter(s -> !s.isEmpty())
        .toList();

    var origenes = Arrays.stream(r.get("DESCRIPCION_ORIGEN_BLOQUEO").split(","))
        .map(String::trim)
        .filter(s -> !s.isEmpty())
        .toList();

    return new BlockingConfig(
        r.get("MERCADO"),
        r.get("CADENA"),
        r.get("PAIS"),
        r.get("ORIGEN"),
        r.get("DESTINO"),
        r.get("FECHA_SIGUIENTE_EJECUCION"),
        Integer.parseInt(r.get("INTERVALO")),
        r.get("DESCRIPCION"),
        codigos,
        origenes
    );
  }
}
