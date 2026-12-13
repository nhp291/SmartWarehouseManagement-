package com.iscms.backend.reporting.dto;

import java.math.BigDecimal;
import java.time.LocalDate;

public record InboundOutboundChartPoint(
        LocalDate date,
        BigDecimal inboundQuantity,
        BigDecimal outboundQuantity
) {}
