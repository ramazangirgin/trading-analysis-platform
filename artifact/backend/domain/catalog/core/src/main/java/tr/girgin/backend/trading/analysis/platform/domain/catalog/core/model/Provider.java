package tr.girgin.backend.trading.analysis.platform.domain.catalog.core.model;

import java.util.List;

public record Provider(
        String id,
        // null for keyless providers (Ollama, Bedrock)
        String apiKeyEnv,
        boolean customModelAllowed,
        List<ModelOption> quickModels,
        List<ModelOption> deepModels) {}
