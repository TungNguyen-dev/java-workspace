package tungnn.tutor.java.foundation.jdbc;

public record ConnectionConfig(String url, String user, String password, String schema) {

    public ConnectionConfig {
        if (url == null || url.isBlank()) {
            throw new IllegalArgumentException("url must not be blank");
        }
        if (user == null || user.isBlank()) {
            throw new IllegalArgumentException("user must not be blank");
        }
    }

    @Override
    public String toString() {
        return "ConnectionConfig[url=" + JdbcUrlUtils.maskPassword(url) + ", user=" + user + ", password="
                + (password == null ? null : "***") + ", schema=" + schema + "]";
    }
}
