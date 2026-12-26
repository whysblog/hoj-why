package top.hcode.hoj.common.domain;

public class DomainContext {
    public static final String DEFAULT_DOMAIN = "system";
    public static final String HEADER_DOMAIN_ID = "X-Domain-Id";

    private static final ThreadLocal<String> CURRENT_DOMAIN = new ThreadLocal<>();

    public static void setDomainId(String domainId) {
        if (domainId == null || domainId.trim().isEmpty()) {
            CURRENT_DOMAIN.set(DEFAULT_DOMAIN);
        } else {
            CURRENT_DOMAIN.set(domainId.trim());
        }
    }

    public static String getDomainId() {
        String id = CURRENT_DOMAIN.get();
        return (id == null || id.isEmpty()) ? DEFAULT_DOMAIN : id;
    }

    public static boolean isDefaultDomain() {
        return DEFAULT_DOMAIN.equals(getDomainId());
    }

    public static void clear() {
        CURRENT_DOMAIN.remove();
    }
}
