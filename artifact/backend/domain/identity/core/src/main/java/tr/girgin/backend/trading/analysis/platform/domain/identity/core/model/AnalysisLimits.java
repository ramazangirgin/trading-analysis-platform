package tr.girgin.backend.trading.analysis.platform.domain.identity.core.model;

import java.util.OptionalInt;

public record AnalysisLimits(OptionalInt day, OptionalInt week, OptionalInt month) {}
