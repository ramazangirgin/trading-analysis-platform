package tr.girgin.backend.trading.analysis.platform.domain.catalog.core.model;

import java.util.List;
import org.jspecify.annotations.Nullable;

public record Provider(
        String id,
        // null for keyless providers (Ollama, Bedrock)
        @Nullable String apiKeyEnv,
        boolean customModelAllowed,
        List<ModelOption> quickModels,
        List<ModelOption> deepModels) {}
