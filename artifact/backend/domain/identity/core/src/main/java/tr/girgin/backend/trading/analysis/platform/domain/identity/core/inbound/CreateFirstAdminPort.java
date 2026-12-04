package tr.girgin.backend.trading.analysis.platform.domain.identity.core.inbound;

public interface CreateFirstAdminPort {

    // Does nothing when a user exists, so a restart never resets a password. A generated password is
    // logged once, at WARN, after the user is saved; a configured one is never logged. A configured
    // password that breaks the policy throws IllegalStateException, which stops the startup.
    void createFirstAdminIfNoUser();
}
