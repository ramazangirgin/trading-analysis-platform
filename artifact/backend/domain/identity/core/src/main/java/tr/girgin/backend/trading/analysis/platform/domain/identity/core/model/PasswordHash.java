package tr.girgin.backend.trading.analysis.platform.domain.identity.core.model;

public record PasswordHash(String value) {

    @Override
    public String toString() {
        return "PasswordHash[***]";
    }
}
