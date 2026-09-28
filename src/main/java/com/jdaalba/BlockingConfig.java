package com.jdaalba;

import java.util.List;

public record BlockingConfig(
    String mercado,
    String cadena,
    String pais,
    String origen,
    String destino,
    String fechaSiguienteEjecucion,
    int intervalo,
    String descripcion,
    List<String> codigosBloqueo,
    List<String> origenesBloqueo
) {}
