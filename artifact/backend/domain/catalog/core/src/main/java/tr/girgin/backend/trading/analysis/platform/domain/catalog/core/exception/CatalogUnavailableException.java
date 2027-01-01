package tr.girgin.backend.trading.analysis.platform.domain.catalog.core.exception;

import org.jspecify.annotations.Nullable;

public class CatalogUnavailableException extends RuntimeException {

    public CatalogUnavailableException(String message, @Nullable Throwable cause) {
        super(message, cause);
    }
}
