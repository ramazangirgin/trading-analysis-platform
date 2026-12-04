package tr.girgin.backend.trading.analysis.platform.domain.identity.core.model;

public record RoleId(String value) {

    // Seeded with this ID by V3__seed_admin_role.sql.
    public static final RoleId ADMIN = new RoleId("ADMIN");

    // Seeded with this ID by V4__seed_analyst_and_viewer_roles.sql.
    public static final RoleId ANALYST = new RoleId("ANALYST");

    // Seeded with this ID by V4__seed_analyst_and_viewer_roles.sql.
    public static final RoleId VIEWER = new RoleId("VIEWER");

    // Seeded with this ID by V10__grant_analysis_share_and_seed_publisher_role.sql.
    public static final RoleId PUBLISHER = new RoleId("PUBLISHER");
}
