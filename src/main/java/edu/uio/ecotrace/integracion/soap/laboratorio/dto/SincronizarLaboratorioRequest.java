package edu.uio.ecotrace.integracion.soap.laboratorio.dto;

import java.time.LocalDate;

/** Rango a consultar al laboratorio. Si faltan fechas se usan los últimos 30 días. */
public record SincronizarLaboratorioRequest(LocalDate desde, LocalDate hasta, String puntoId) {
}
